"""Habitudes d'un senior : reference (28 jours), situation recente (7 jours) et tendance a 7 jours."""
from dataclasses import dataclass

import numpy as np
import pandas as pd
from scipy import stats

from ..catalog import METRICS, Metric
from ..models import TrendDirection
from .series import BASELINE_DAYS, MIN_BASELINE_DAYS, MIN_RECENT_DAYS, RECENT_DAYS, spread

HORIZON_DAYS = 7
TREND_DAYS = 28
MIN_TREND_POINTS = 10


@dataclass
class Habit:
    metric: Metric
    mean: float
    std: float
    days: int
    recent: float | None  # None : pas assez de donnees recentes, on n'en dit rien

    @property
    def relative_change(self) -> float:
        if self.recent is None or self.mean == 0:
            return 0.0
        return (self.recent - self.mean) / abs(self.mean)

    @property
    def changed(self) -> bool:
        """Ecart a la fois assez grand (en %) et inhabituel pour CE senior (au moins 1 ecart-type)."""
        if self.recent is None:
            return False
        return (abs(self.relative_change) >= self.metric.threshold
                and abs(self.recent - self.mean) >= spread(self.std, self.mean))

    @property
    def favourable(self) -> bool:
        return self.changed and ((self.metric.better == "up" and self.recent > self.mean)
                                 or (self.metric.better == "down" and self.recent < self.mean))

    @property
    def out_of_comfort(self) -> bool:
        if self.recent is None or self.metric.comfort is None:
            return False
        low, high = self.metric.comfort
        return not low <= self.recent <= high


@dataclass
class Trend:
    metric: Metric
    current: float
    predicted: float
    direction: TrendDirection


def habits(table: pd.DataFrame) -> list[Habit]:
    result = []
    for key in table.columns:
        series = table[key]
        reference = series.iloc[:-RECENT_DAYS].tail(BASELINE_DAYS).dropna()
        recent = series.tail(RECENT_DAYS).dropna()
        if len(reference) < MIN_BASELINE_DAYS:
            continue
        result.append(Habit(METRICS[key], float(reference.mean()), float(reference.std()), len(reference),
                            float(recent.mean()) if len(recent) >= MIN_RECENT_DAYS else None))
    return result


def trend(series: pd.Series, metric: Metric) -> Trend | None:
    """
    Droite de regression sur 28 jours, prolongee de 7 jours. La tendance n'est UP ou DOWN que si
    la pente est significative (p < 0,05) et represente un changement d'au moins `threshold`.
    """
    window = series.tail(TREND_DAYS)
    known = window.notna().to_numpy()
    if known.sum() < MIN_TREND_POINTS or window.tail(RECENT_DAYS).notna().sum() < MIN_RECENT_DAYS:
        return None
    x = np.arange(len(window))[known]
    y = window.to_numpy(dtype=float)[known]
    if np.ptp(y) == 0:
        return Trend(metric, float(y[-1]), float(y[-1]), TrendDirection.STABLE)
    line = stats.linregress(x, y)
    last = len(window) - 1
    start = line.intercept + line.slope * x[0]
    current = line.intercept + line.slope * last
    change = (current - start) / max(abs(y.mean()), 1e-6)
    if line.pvalue >= 0.05 or abs(change) < metric.threshold:
        # Pas de tendance nette : la meilleure prevision est la moyenne recente
        level = float(window.tail(RECENT_DAYS).mean())
        return Trend(metric, level, level, TrendDirection.STABLE)
    predicted = max(0.0, current + line.slope * HORIZON_DAYS)
    return Trend(metric, float(current), float(predicted),
                 TrendDirection.UP if line.slope > 0 else TrendDirection.DOWN)


def trends(table: pd.DataFrame) -> dict[str, Trend]:
    found = {key: trend(table[key], METRICS[key]) for key in table.columns}
    return {key: value for key, value in found.items() if value is not None}


def forecast_error(tables: dict[str, pd.DataFrame]) -> dict:
    """Controle honnete : prevoir les 7 derniers jours avec les donnees d'avant, et comparer au reel.
    naive = « la valeur sera la meme que la derniere connue » : le modele doit faire mieux."""
    errors, naive = [], []
    for table in tables.values():
        for key in table.columns:
            past, real = table[key].iloc[:-HORIZON_DAYS], table[key].tail(1).iloc[0]
            found = trend(past, METRICS[key]) if len(past) else None
            if found is None or not np.isfinite(real) or real == 0:
                continue
            errors.append(abs(found.predicted - real) / abs(real))
            naive.append(abs(past.dropna().iloc[-1] - real) / abs(real))
    if not errors:
        return {"evaluated": 0}
    return {"evaluated": len(errors), "medianErrorPercent": round(100 * float(np.median(errors)), 1),
            "naiveMedianErrorPercent": round(100 * float(np.median(naive)), 1)}
