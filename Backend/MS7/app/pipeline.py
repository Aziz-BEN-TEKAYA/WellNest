"""Chaine d'analyse complete : series -> habitudes, tendances, anomalies, profils -> rapport du jour."""
import logging
from dataclasses import dataclass
from datetime import timedelta

from sqlalchemy import delete, func, select
from sqlalchemy.orm import Session

from . import config
from .analysis import anomalies, clusters, habits, report, series
from .models import (AiRecord, AnomalyResult, ClusterAssignment, DailyReport, ModelVersion, Recommendation,
                     TrendForecast, UserBaseline)

log = logging.getLogger("ms7.pipeline")


@dataclass
class NewReport:
    report_id: int
    user_id: str
    date: str
    to_watch: int
    simulated: bool


def analyse(session: Session) -> list[NewReport]:
    """
    Recalcule tout a partir des AiRecord, dans UNE transaction (un lecteur voit l'ancien resultat
    complet ou le nouveau). Retourne les rapports crees pour la premiere fois aujourd'hui.
    """
    today = config.today()
    tables = series.load_daily(session, today)

    for table in (AnomalyResult, UserBaseline, TrendForecast, ClusterAssignment):
        session.execute(delete(table))

    days, anomaly_metrics = anomalies.detect(tables)
    groups, cluster_metrics = clusters.cluster(tables)
    version = _version(session, "isolation-forest", anomaly_metrics)
    _version(session, "k-means", cluster_metrics)
    _version(session, "linear-trend", habits.forecast_error(tables))

    session.add_all(AnomalyResult(
        model_version_id=version.id, user_id=d.user_id, date=d.day, score=d.score, is_anomaly=d.is_anomaly,
        signals=d.signals, explanation=d.explanation) for d in days)
    session.add_all(ClusterAssignment(user_id=u, cluster_id=c, label=label, computed_at=config.now())
                    for u, (c, label) in groups.items())

    yesterday = {d.user_id: d for d in days if d.day == today - timedelta(days=1)}
    demo_users = set(session.scalars(select(AiRecord.user_id).where(AiRecord.demo).distinct()))
    created = []
    for user, table in tables.items():
        user_habits, user_trends = habits.habits(table), habits.trends(table)
        session.add_all(UserBaseline(
            user_id=user, metric=h.metric.key, mean=h.mean, std_dev=h.std, recent_mean=h.recent, days=h.days,
            window_days=series.BASELINE_DAYS) for h in user_habits)
        session.add_all(TrendForecast(
            user_id=user, metric=key, horizon_days=habits.HORIZON_DAYS, current_value=t.current,
            predicted_value=t.predicted, trend=t.direction.value) for key, t in user_trends.items())
        content = report.build(user_habits, user_trends, yesterday.get(user))
        new = _save_report(session, user, today, content, user in demo_users)
        if new:
            created.append(new)
    session.commit()
    log.info("Analyse terminée : %d senior(s), %d nouveau(x) rapport(s)", len(tables), len(created))
    return created


def _save_report(session: Session, user: str, today, content: report.Report, simulated: bool) -> NewReport | None:
    row = session.scalar(select(DailyReport).where(DailyReport.user_id == user, DailyReport.date == today))
    is_new = row is None
    if is_new:
        row = DailyReport(user_id=user, date=today, summary="", going_well=[], to_watch=[], limits_note="")
        session.add(row)
    # Le texte de l'IA locale n'est garde que si les faits n'ont pas change
    if is_new or (row.going_well, row.to_watch) != (content.going_well, content.to_watch):
        row.summary, row.generated_by = content.summary, "RULES"
    row.going_well, row.to_watch = content.going_well, content.to_watch
    row.limits_note, row.simulated = report.LIMITS_NOTE, simulated
    row.recommendations = [Recommendation(domain=i.domain.value, message=i.message, reason=i.reason, priority=n)
                           for n, i in enumerate(content.ideas, start=1)]
    session.flush()
    return NewReport(row.id, user, today.isoformat(), len(row.to_watch), simulated) if is_new else None


def _version(session: Session, name: str, metrics: dict) -> ModelVersion:
    last = session.scalar(select(func.max(ModelVersion.version)).where(ModelVersion.name == name)) or 0
    version = ModelVersion(name=name, version=last + 1, trained_at=config.now(), metrics=metrics)
    session.add(version)
    session.flush()
    # 30 versions gardees ; AnomalyResult est recalcule a chaque fois, les anciennes ne servent plus
    session.execute(delete(ModelVersion).where(ModelVersion.name == name, ModelVersion.version <= last - 29))
    return version
