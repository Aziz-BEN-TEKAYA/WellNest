"""Collecte : GET .../export/ai de chaque microservice (REST, trouve par Eureka), puis analyse."""
import asyncio
import logging
from dataclasses import dataclass
from datetime import datetime

import httpx
from pydantic import BaseModel, Field, ValidationError
from sqlalchemy import delete, insert, select, update
from sqlalchemy.orm import Session

from . import config, eureka, events, llm
from .config import settings
from .db import SessionLocal
from .models import AiRecord, Domain, JobStatus, SyncJob
from .pipeline import analyse

log = logging.getLogger("ms7.collector")


@dataclass(frozen=True)
class Source:
    service: str
    domain: Domain
    path: str
    port: int  # utilise seulement si Eureka est desactive (WELLNEST_EUREKA_ENABLED=false)


SOURCES = [
    Source("MS1", Domain.NUTRITION, "/api/nutrition/export/ai", 8081),
    Source("MS2", Domain.ACTIVITY, "/api/v1/activity/export/ai", 8082),
    Source("MS3", Domain.HEALTH, "/api/health/export/ai", 8083),
    Source("MS4", Domain.SLEEP, "/api/v1/sleep-wellness/export/ai", 8084),
    Source("MS5", Domain.SOCIAL, "/api/ms5/export/ai", 8085),
    Source("MS6", Domain.STORE, "/api/v1/store/export/ai", 8086),
]


class ExportRecord(BaseModel):
    """Format d'echange commun (README de MS7)."""
    userId: str = Field(min_length=1, max_length=100)
    timestamp: datetime
    metric: str = Field(min_length=1, max_length=60)
    value: float = Field(allow_inf_nan=False)
    unit: str | None = Field(None, max_length=20)
    source: str | None = Field(None, max_length=30)
    quality: str | None = Field(None, max_length=30)

    def local_time(self) -> datetime:
        if self.timestamp.tzinfo:
            return self.timestamp.astimezone(config.ZONE).replace(tzinfo=None)
        return self.timestamp


@dataclass
class Fetched:
    source: Source
    status: str  # OK, NOT_AVAILABLE (endpoint pas encore developpe), UNREACHABLE, ERROR
    records: list[ExportRecord]
    rejected: int = 0
    detail: str | None = None


async def _token(client: httpx.AsyncClient) -> str | None:
    """Token du compte technique de MS7 (client credentials), seulement si la securite est active."""
    if not settings.security_enabled:
        return None
    response = await client.post(f"{settings.keycloak_realm_uri}/protocol/openid-connect/token", data={
        "grant_type": "client_credentials", "client_id": settings.client_id,
        "client_secret": settings.client_secret})
    response.raise_for_status()
    return response.json()["access_token"]


async def _fetch(client: httpx.AsyncClient, source: Source, token: str | None) -> Fetched:
    # Jamais de port devine quand Eureka est actif : un autre programme peut l'occuper
    # (Oracle utilise aussi 8081) et il recevrait le token du compte technique.
    base = (await eureka.find(client, source.service) if settings.eureka_enabled
            else f"http://localhost:{source.port}")
    if base is None:
        return Fetched(source, "UNREACHABLE", [], detail="Absent d'Eureka")
    headers = {"Authorization": f"Bearer {token}"} if token else {}
    try:
        response = await client.get(base + source.path, headers=headers)
    except httpx.HTTPError as error:
        return Fetched(source, "UNREACHABLE", [], detail=type(error).__name__)
    if response.status_code == 404:
        return Fetched(source, "NOT_AVAILABLE", [], detail="GET /export/ai pas encore développé")
    try:
        rows = response.json() if response.status_code == 200 else None
    except ValueError:
        rows = None
    if not isinstance(rows, list):
        return Fetched(source, "ERROR", [], detail=f"HTTP {response.status_code}, liste JSON attendue")
    records, rejected = [], 0
    for row in rows:
        try:
            records.append(ExportRecord.model_validate(row))
        except ValidationError:
            rejected += 1
    return Fetched(source, "OK", records, rejected)


def _store(session: Session, job_id: int, fetched: Fetched) -> None:
    """
    L'export est complet : il remplace l'ancien contenu du domaine (les suppressions sont donc suivies).
    Une source en panne ne passe pas ici : ses anciennes donnees sont gardees.
    Les donnees de demo d'un senior disparaissent des que ses vraies donnees arrivent pour ce domaine.
    """
    domain = fetched.source.domain.value
    session.execute(delete(AiRecord).where(AiRecord.domain == domain, AiRecord.demo.is_(False)))
    if not fetched.records:
        return
    real_users = {r.userId for r in fetched.records}
    demo_users = set(session.scalars(select(AiRecord.user_id).where(AiRecord.domain == domain).distinct()))
    for user in real_users & demo_users:
        session.execute(delete(AiRecord).where(AiRecord.domain == domain, AiRecord.user_id == user))
    session.execute(insert(AiRecord), [dict(
        sync_job_id=job_id, user_id=r.userId, timestamp=r.local_time(), domain=domain, metric=r.metric,
        value=r.value, unit=r.unit, source=r.source, quality=r.quality, demo=False) for r in fetched.records])


def _finish(job_id: int, results: list[Fetched]):
    with SessionLocal() as session:
        for fetched in results:
            if fetched.status == "OK":
                _store(session, job_id, fetched)
        job = session.get(SyncJob, job_id)
        job.records_imported = sum(len(f.records) for f in results)
        job.sources = {f.source.service: {"status": f.status, "records": len(f.records), "rejected": f.rejected,
                                          "detail": f.detail} for f in results}
        statuses = {f.status for f in results}
        broken = statuses & {"UNREACHABLE", "ERROR"}
        status = (JobStatus.FAILED if broken and "OK" not in statuses
                  else JobStatus.PARTIAL if broken else JobStatus.SUCCESS)
        created = analyse(session)
        job.status, job.finished_at = status.value, config.now()
        session.commit()
        return created


class Collector:
    """Une seule analyse a la fois (verrou) ; les evenements proches sont regroupes."""

    def __init__(self) -> None:
        self.lock = asyncio.Lock()
        self.tasks: set[asyncio.Task] = set()
        self.running_job: int | None = None
        self.pending_event = False

    def spawn(self, coroutine) -> None:
        task = asyncio.create_task(coroutine)
        self.tasks.add(task)  # garde une reference, sinon la tache peut etre supprimee en cours de route
        task.add_done_callback(self.tasks.discard)

    async def start(self, trigger: str) -> int:
        """Cree la collecte et la lance en arriere-plan. Si une collecte tourne deja, renvoie celle-ci."""
        if self.running_job is not None:
            return self.running_job
        with SessionLocal() as session:
            job = SyncJob(trigger=trigger, started_at=config.now(), status=JobStatus.RUNNING.value, sources={})
            session.add(job)
            session.commit()
            self.running_job = job.id
        self.spawn(self._run(job.id))
        return job.id

    async def _run(self, job_id: int) -> None:
        try:
            async with self.lock:
                async with httpx.AsyncClient(timeout=15) as client:
                    token = await _token(client)
                    results = await asyncio.gather(*(_fetch(client, s, token) for s in SOURCES))
                created = await asyncio.to_thread(_finish, job_id, results)
            log.info("Collecte %d : %s", job_id, {r.source.service: r.status for r in results})
        except Exception as error:  # tache de fond : l'erreur doit rester visible dans SyncJob
            log.exception("Collecte %d en échec", job_id)
            with SessionLocal() as session:
                session.execute(update(SyncJob).where(SyncJob.id == job_id).values(
                    status=JobStatus.FAILED.value, finished_at=config.now(), error=repr(error)[:500]))
                session.commit()
            return
        finally:
            self.running_job = None
        await self.after_analysis(created)

    async def after_analysis(self, created) -> None:
        await events.publish_reports(created)
        await llm.improve_summaries()

    async def train(self) -> None:
        """Recalcule les modeles sur les donnees deja collectees."""
        async with self.lock:
            created = await asyncio.to_thread(_analyse_only)
        await self.after_analysis(created)

    async def on_event(self, topic: str) -> None:
        """Plusieurs evenements en 20 s ne declenchent qu'une seule collecte."""
        if self.pending_event:
            return
        self.pending_event = True
        log.info("Événement %s : nouvelle analyse dans 20 s", topic)
        await asyncio.sleep(20)
        while self.running_job is not None:
            await asyncio.sleep(1)
        self.pending_event = False
        await self.start("EVENT")


def _analyse_only():
    with SessionLocal() as session:
        return analyse(session)


def close_interrupted_jobs() -> None:
    """MS7 arrete pendant une collecte : elle ne doit pas rester RUNNING pour toujours."""
    with SessionLocal() as session:
        session.execute(update(SyncJob).where(SyncJob.status == JobStatus.RUNNING.value).values(
            status=JobStatus.FAILED.value, finished_at=config.now(), error="Service arrêté pendant la collecte"))
        session.commit()


def last_success() -> datetime | None:
    with SessionLocal() as session:
        return session.scalar(select(SyncJob.finished_at).where(
            SyncJob.status.in_([JobStatus.SUCCESS.value, JobStatus.PARTIAL.value]))
            .order_by(SyncJob.id.desc()).limit(1))


collector = Collector()
