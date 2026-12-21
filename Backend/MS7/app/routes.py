"""Les 10 endpoints REST de l'AI Engine (base /api/v1/ai)."""
from datetime import date, datetime

from fastapi import APIRouter, Depends, HTTPException, Query
from pydantic import BaseModel, ConfigDict
from pydantic.alias_generators import to_camel
from sqlalchemy import select
from sqlalchemy.orm import Session

from . import config
from .catalog import METRICS
from .collector import collector
from .db import get_session
from .models import (AnomalyResult, ClusterAssignment, DailyReport, Domain, ModelVersion, SyncJob, TrendDirection,
                     TrendForecast, UserBaseline)
from .security import require_access, require_admin

router = APIRouter(prefix="/api/v1/ai")


class Dto(BaseModel):
    """JSON en camelCase, comme les microservices Java."""
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True, from_attributes=True)


class SyncJobDto(Dto):
    id: int
    trigger: str
    started_at: datetime
    finished_at: datetime | None
    status: str
    records_imported: int
    sources: dict
    error: str | None


class BaselineDto(Dto):
    metric: str
    label: str
    unit: str
    mean: float
    std_dev: float
    recent_mean: float | None
    days: int
    window_days: int


class AnomalyDto(Dto):
    date: date
    score: float
    is_anomaly: bool
    signals: list[str]
    explanation: str


class ClusterDto(Dto):
    cluster_id: int | None
    label: str
    computed_at: datetime | None


class TrendDto(Dto):
    metric: str
    label: str
    unit: str
    horizon_days: int
    current_value: float
    predicted_value: float
    trend: TrendDirection


class RecommendationDto(Dto):
    domain: Domain
    message: str
    reason: str
    priority: int


class DailyReportDto(Dto):
    user_id: str
    date: date
    summary: str
    going_well: list[str]
    to_watch: list[str]
    ideas: list[str]
    limits_note: str
    generated_by: str
    simulated: bool


class ModelDto(Dto):
    name: str
    version: int
    trained_at: datetime
    metrics: dict


# ---------- 1. Collecte ----------
@router.post("/sync", status_code=202, response_model=SyncJobDto, tags=["1. Collecte des données"],
             dependencies=[Depends(require_admin)], summary="Lancer la collecte des 6 microservices")
async def start_sync(session: Session = Depends(get_session)):
    """Répond tout de suite (202). Suivre l'avancement avec GET /sync/{jobId}."""
    return session.get(SyncJob, await collector.start("MANUAL"))


@router.get("/sync/{job_id}", response_model=SyncJobDto, tags=["1. Collecte des données"],
            dependencies=[Depends(require_admin)], summary="Suivre une collecte")
def get_sync(job_id: int, session: Session = Depends(get_session)):
    job = session.get(SyncJob, job_id)
    if job is None:
        raise HTTPException(404, f"Collecte introuvable (id = {job_id})")
    return job


# ---------- 2. Habitudes ----------
@router.get("/users/{user_id}/baseline", response_model=list[BaselineDto], tags=["2. Analyse des habitudes"],
            summary="Référence des habitudes (28 jours) et moyenne des 7 derniers jours")
def baseline(user_id: str = Depends(require_access), session: Session = Depends(get_session)):
    rows = session.scalars(select(UserBaseline).where(UserBaseline.user_id == user_id)
                           .order_by(UserBaseline.id)).all()
    if not rows:
        raise HTTPException(404, "Pas encore assez de données pour ce senior")
    return [BaselineDto(metric=r.metric, label=METRICS[r.metric].label, unit=METRICS[r.metric].unit,
                        mean=round(r.mean, 2), std_dev=round(r.std_dev, 2),
                        recent_mean=None if r.recent_mean is None else round(r.recent_mean, 2),
                        days=r.days, window_days=r.window_days) for r in rows]


@router.get("/users/{user_id}/anomalies", response_model=list[AnomalyDto], tags=["2. Analyse des habitudes"],
            summary="Journées inhabituelles (Isolation Forest)")
def anomalies(user_id: str = Depends(require_access), from_: date | None = Query(None, alias="from"),
              to: date | None = None, only_anomalies: bool = Query(True, alias="onlyAnomalies"),
              session: Session = Depends(get_session)):
    if from_ and to and from_ > to:
        raise HTTPException(400, "La date de début doit précéder la date de fin")
    query = select(AnomalyResult).where(AnomalyResult.user_id == user_id)
    if from_:
        query = query.where(AnomalyResult.date >= from_)
    if to:
        query = query.where(AnomalyResult.date <= to)
    if only_anomalies:
        query = query.where(AnomalyResult.is_anomaly)
    return session.scalars(query.order_by(AnomalyResult.date.desc())).all()


@router.get("/users/{user_id}/cluster", response_model=ClusterDto, tags=["2. Analyse des habitudes"],
            summary="Profil de comportement (K-Means)")
def cluster(user_id: str = Depends(require_access), session: Session = Depends(get_session)):
    return session.get(ClusterAssignment, user_id) or ClusterDto(
        cluster_id=None, label="Pas encore assez de données pour établir un profil", computed_at=None)


# ---------- 3. Tendances et conseils ----------
@router.get("/users/{user_id}/trends", response_model=list[TrendDto], tags=["3. Tendances et recommandations"],
            summary="Tendance et prévision à 7 jours")
def trends(user_id: str = Depends(require_access),
           metric: str | None = Query(None, examples=["daily_steps"]), session: Session = Depends(get_session)):
    if metric is not None and metric not in METRICS:
        raise HTTPException(400, f"Métrique inconnue. Valeurs possibles : {', '.join(METRICS)}")
    query = select(TrendForecast).where(TrendForecast.user_id == user_id)
    if metric:
        query = query.where(TrendForecast.metric == metric)
    return [TrendDto(metric=r.metric, label=METRICS[r.metric].label, unit=METRICS[r.metric].unit,
                     horizon_days=r.horizon_days, current_value=round(r.current_value, 2),
                     predicted_value=round(r.predicted_value, 2), trend=r.trend)
            for r in session.scalars(query.order_by(TrendForecast.id))]


@router.get("/users/{user_id}/recommendations", response_model=list[RecommendationDto],
            tags=["3. Tendances et recommandations"], summary="Conseils croisés entre les domaines, avec leur raison")
def recommendations(user_id: str = Depends(require_access), session: Session = Depends(get_session)):
    report = _report(session, user_id, None)
    return report.recommendations if report else []


# ---------- 4. Rapport du jour ----------
def _report(session: Session, user_id: str, day: date | None) -> DailyReport | None:
    """Sans date : le rapport d'aujourd'hui, jamais un ancien rapport presente comme celui du jour."""
    return session.scalar(select(DailyReport).where(
        DailyReport.user_id == user_id, DailyReport.date == (day or config.today())))


@router.get("/users/{user_id}/daily-report", response_model=DailyReportDto, tags=["4. Rapport du jour"],
            summary="Rapport en langage simple")
def daily_report(user_id: str = Depends(require_access), day: date | None = Query(None, alias="date"),
                 session: Session = Depends(get_session)):
    report = _report(session, user_id, day)
    if report is None:
        raise HTTPException(404, "Aucun rapport pour ce jour")
    return DailyReportDto(
        user_id=report.user_id, date=report.date, summary=report.summary, going_well=report.going_well,
        to_watch=report.to_watch, ideas=[r.message for r in report.recommendations],
        limits_note=report.limits_note, generated_by=report.generated_by, simulated=report.simulated)


# ---------- 5. Modeles ----------
@router.post("/models/train", status_code=202, tags=["5. Modèles d'IA"], dependencies=[Depends(require_admin)],
             summary="Ré-entraîner les modèles sur les données déjà collectées")
async def train():
    collector.spawn(collector.train())
    return {"status": "ACCEPTED", "message": "Entraînement lancé. Résultats : GET /api/v1/ai/models/metrics"}


@router.get("/models/metrics", response_model=list[ModelDto], tags=["5. Modèles d'IA"],
            dependencies=[Depends(require_admin)], summary="Scores de la dernière version de chaque modèle")
def model_metrics(session: Session = Depends(get_session)):
    latest = {}
    for row in session.scalars(select(ModelVersion).order_by(ModelVersion.version)):
        latest[row.name] = row
    return list(latest.values())
