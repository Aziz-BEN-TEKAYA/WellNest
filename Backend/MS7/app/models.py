"""Entites de MS7 (diagramme de classes « Conception et Interactions »)."""
from datetime import date, datetime
from enum import Enum

from sqlalchemy import JSON, Boolean, Date, DateTime, Float, ForeignKey, Index, Integer, String, Text, UniqueConstraint
from sqlalchemy.orm import Mapped, mapped_column, relationship

from .db import Base


class Domain(str, Enum):
    HEALTH = "HEALTH"
    ACTIVITY = "ACTIVITY"
    NUTRITION = "NUTRITION"
    SLEEP = "SLEEP"
    SOCIAL = "SOCIAL"
    STORE = "STORE"  # « HOME » dans la conception initiale : Smart Home est devenu Equipment Store


class JobStatus(str, Enum):
    RUNNING = "RUNNING"
    SUCCESS = "SUCCESS"
    PARTIAL = "PARTIAL"  # au moins un microservice n'a pas repondu
    FAILED = "FAILED"


class TrendDirection(str, Enum):
    UP = "UP"
    STABLE = "STABLE"
    DOWN = "DOWN"


class SyncJob(Base):
    __tablename__ = "sync_job"
    id: Mapped[int] = mapped_column(primary_key=True)
    trigger: Mapped[str] = mapped_column(String(20))  # MANUAL, NIGHTLY, EVENT, STARTUP
    started_at: Mapped[datetime] = mapped_column(DateTime)
    finished_at: Mapped[datetime | None] = mapped_column(DateTime)
    status: Mapped[str] = mapped_column(String(10))
    records_imported: Mapped[int] = mapped_column(Integer, default=0)
    sources: Mapped[dict] = mapped_column(JSON, default=dict)  # resultat par microservice
    error: Mapped[str | None] = mapped_column(String(500))


class AiRecord(Base):
    """Une mesure au format commun. demo=True : donnee simulee en attendant les vraies."""
    __tablename__ = "ai_record"
    __table_args__ = (Index("ix_record_user_metric", "user_id", "metric"),)
    id: Mapped[int] = mapped_column(primary_key=True)
    sync_job_id: Mapped[int | None] = mapped_column(ForeignKey("sync_job.id"))
    user_id: Mapped[str] = mapped_column(String(100))
    timestamp: Mapped[datetime] = mapped_column(DateTime)
    domain: Mapped[str] = mapped_column(String(20), index=True)
    metric: Mapped[str] = mapped_column(String(60))
    value: Mapped[float] = mapped_column(Float)
    unit: Mapped[str | None] = mapped_column(String(20))
    source: Mapped[str | None] = mapped_column(String(30))
    quality: Mapped[str | None] = mapped_column(String(30))
    demo: Mapped[bool] = mapped_column(Boolean, default=False)


class UserBaseline(Base):
    __tablename__ = "user_baseline"
    id: Mapped[int] = mapped_column(primary_key=True)
    user_id: Mapped[str] = mapped_column(String(100), index=True)
    metric: Mapped[str] = mapped_column(String(60))
    mean: Mapped[float] = mapped_column(Float)
    std_dev: Mapped[float] = mapped_column(Float)
    recent_mean: Mapped[float | None] = mapped_column(Float)  # 7 derniers jours
    days: Mapped[int] = mapped_column(Integer)  # jours avec une donnee
    window_days: Mapped[int] = mapped_column(Integer)


class ModelVersion(Base):
    __tablename__ = "model_version"
    id: Mapped[int] = mapped_column(primary_key=True)
    name: Mapped[str] = mapped_column(String(40), index=True)
    version: Mapped[int] = mapped_column(Integer)
    trained_at: Mapped[datetime] = mapped_column(DateTime)
    metrics: Mapped[dict] = mapped_column(JSON)


class AnomalyResult(Base):
    __tablename__ = "anomaly_result"
    id: Mapped[int] = mapped_column(primary_key=True)
    model_version_id: Mapped[int] = mapped_column(ForeignKey("model_version.id"))
    user_id: Mapped[str] = mapped_column(String(100), index=True)
    date: Mapped[date] = mapped_column(Date)
    score: Mapped[float] = mapped_column(Float)
    is_anomaly: Mapped[bool] = mapped_column(Boolean)
    signals: Mapped[list] = mapped_column(JSON)  # metriques inhabituelles
    explanation: Mapped[str] = mapped_column(Text)


class ClusterAssignment(Base):
    __tablename__ = "cluster_assignment"
    user_id: Mapped[str] = mapped_column(String(100), primary_key=True)
    cluster_id: Mapped[int] = mapped_column(Integer)
    label: Mapped[str] = mapped_column(String(120))
    computed_at: Mapped[datetime] = mapped_column(DateTime)


class TrendForecast(Base):
    __tablename__ = "trend_forecast"
    id: Mapped[int] = mapped_column(primary_key=True)
    user_id: Mapped[str] = mapped_column(String(100), index=True)
    metric: Mapped[str] = mapped_column(String(60))
    horizon_days: Mapped[int] = mapped_column(Integer)
    current_value: Mapped[float] = mapped_column(Float)
    predicted_value: Mapped[float] = mapped_column(Float)
    trend: Mapped[str] = mapped_column(String(10))


class DailyReport(Base):
    __tablename__ = "daily_report"
    __table_args__ = (UniqueConstraint("user_id", "date", name="uk_report_user_date"),)
    id: Mapped[int] = mapped_column(primary_key=True)
    user_id: Mapped[str] = mapped_column(String(100), index=True)
    date: Mapped[date] = mapped_column(Date)
    summary: Mapped[str] = mapped_column(Text)
    going_well: Mapped[list] = mapped_column(JSON)
    to_watch: Mapped[list] = mapped_column(JSON)
    limits_note: Mapped[str] = mapped_column(Text)
    generated_by: Mapped[str] = mapped_column(String(20), default="RULES")  # RULES ou LOCAL_LLM
    simulated: Mapped[bool] = mapped_column(Boolean, default=False)
    recommendations: Mapped[list["Recommendation"]] = relationship(
        cascade="all, delete-orphan", order_by="Recommendation.priority")


class Recommendation(Base):
    __tablename__ = "recommendation"
    id: Mapped[int] = mapped_column(primary_key=True)
    report_id: Mapped[int] = mapped_column(ForeignKey("daily_report.id"), index=True)
    domain: Mapped[str] = mapped_column(String(20))
    message: Mapped[str] = mapped_column(Text)
    reason: Mapped[str] = mapped_column(Text)
    priority: Mapped[int] = mapped_column(Integer)
