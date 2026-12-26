"""Transforme les AiRecord en une serie quotidienne par senior et par metrique."""
from datetime import date, timedelta

import numpy as np
import pandas as pd
from sqlalchemy import select
from sqlalchemy.orm import Session

from ..catalog import METRICS
from ..models import AiRecord

BASELINE_DAYS = 28
RECENT_DAYS = 7
MIN_BASELINE_DAYS = 7
MIN_RECENT_DAYS = 3
IGNORED_QUALITY = {"MISSING", "INVALID", "SUSPECT", "ERROR"}


def load_daily(session: Session, today: date, user_id: str | None = None) -> dict[str, pd.DataFrame]:
    """{userId: tableau jours x metriques}. Un jour sans donnee reste vide (NaN), jamais 0."""
    query = (select(AiRecord.user_id, AiRecord.timestamp, AiRecord.metric, AiRecord.value, AiRecord.quality)
             .where(AiRecord.metric.in_(METRICS)))
    if user_id is not None:
        query = query.where(AiRecord.user_id == user_id)
    rows = session.execute(query).all()
    if not rows:
        return {}
    frame = pd.DataFrame(rows, columns=["user", "timestamp", "metric", "value", "quality"])
    frame["day"] = pd.to_datetime(frame["timestamp"]).dt.normalize()
    # La journee en cours est incomplete : l'analyse s'arrete a hier
    frame = frame[(frame["day"] < pd.Timestamp(today))
                  & ~frame["quality"].fillna("").str.upper().isin(IGNORED_QUALITY)]
    result = {}
    for user, part in frame.groupby("user"):
        columns = {}
        for metric, values in part.groupby("metric"):
            columns[metric] = getattr(values.groupby("day")["value"], METRICS[metric].aggregate)()
        table = pd.DataFrame(columns)
        days = pd.date_range(table.index.min(), pd.Timestamp(today - timedelta(days=1)), freq="D")
        result[user] = table.reindex(days)
    return result


def spread(std: float, mean: float) -> float:
    """Ecart-type avec un plancher (5 % de la moyenne), pour ne pas sur-reagir a une serie constante."""
    return max(std if np.isfinite(std) else 0.0, 0.05 * abs(mean), 1e-6)


def z_scores(table: pd.DataFrame) -> pd.DataFrame:
    """Ecart de chaque jour par rapport aux 28 jours PRECEDENTS du meme senior."""
    previous = table.shift(1).rolling(BASELINE_DAYS, min_periods=MIN_BASELINE_DAYS)
    mean, std = previous.mean(), previous.std()
    floor = (0.05 * mean.abs()).clip(lower=1e-6)
    return ((table - mean) / std.where(std > floor, floor).where(mean.notna())).clip(-6, 6)
