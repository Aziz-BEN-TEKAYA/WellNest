"""
Detection de journees inhabituelles : Isolation Forest (scikit-learn).

Le modele ne voit jamais les valeurs brutes mais l'ecart de chaque jour aux habitudes du MEME senior
(z-score). 2 000 pas peuvent etre normaux pour l'un et inhabituels pour l'autre.
Une donnee absente vaut 0 ecart : une absence de donnees n'est pas une anomalie.
"""
from dataclasses import dataclass, field
from datetime import date

import numpy as np
import pandas as pd
from sklearn.ensemble import IsolationForest

from ..catalog import METRICS
from .series import z_scores

FEATURES = list(METRICS)
MIN_TRAINING_DAYS = 60
MIN_METRICS_PER_DAY = 2
SIGNAL_Z = 2.0  # une metrique est « inhabituelle » au-dela de 2 ecarts-types
CONTAMINATION = 0.05


@dataclass
class DayResult:
    user_id: str
    day: date
    score: float
    is_anomaly: bool
    signals: list[str] = field(default_factory=list)
    unfavourable: int = 0
    explanation: str = ""


def _matrix(tables: dict[str, pd.DataFrame]) -> pd.DataFrame:
    parts = []
    for user, table in tables.items():
        z = z_scores(table).reindex(columns=FEATURES)
        z = z[z.notna().sum(axis=1) >= MIN_METRICS_PER_DAY]
        z.index = pd.MultiIndex.from_product([[user], z.index], names=["user", "day"])
        parts.append(z)
    return pd.concat(parts) if parts else pd.DataFrame(columns=FEATURES)


def _fit(x: np.ndarray) -> IsolationForest:
    return IsolationForest(n_estimators=200, contamination=CONTAMINATION, random_state=42).fit(x)


def _decide(model: IsolationForest, x: np.ndarray) -> tuple[np.ndarray, np.ndarray]:
    """Anomalie = isolee par le modele ET explicable par au moins une metrique inhabituelle."""
    scores = -model.score_samples(x)
    flagged = (model.predict(x) == -1) & (np.abs(x) >= SIGNAL_Z).any(axis=1)
    return scores, flagged


def detect(tables: dict[str, pd.DataFrame]) -> tuple[list[DayResult], dict]:
    matrix = _matrix(tables)
    if len(matrix) < MIN_TRAINING_DAYS:
        return [], {"trained": False, "trainingDays": len(matrix), "requiredDays": MIN_TRAINING_DAYS}
    x = matrix.fillna(0.0).to_numpy(dtype=float)
    scores, flagged = _decide(_fit(x), x)
    results = []
    for (user, day), row, score, anomaly in zip(matrix.index, x, scores, flagged):
        order = np.argsort(-np.abs(row))
        signals = [FEATURES[i] for i in order if abs(row[i]) >= SIGNAL_Z]
        unfavourable = sum(_unfavourable(key, row[FEATURES.index(key)]) for key in signals)
        results.append(DayResult(user, day.date(), round(float(score), 4), bool(anomaly), signals,
                                 unfavourable, _explain(signals, row) if anomaly else "Journée habituelle"))
    return results, {"trained": True, "trainingDays": len(x), "users": len(tables),
                     "anomalies": int(flagged.sum()), **evaluate(matrix)}


def _unfavourable(key: str, z: float) -> bool:
    better = METRICS[key].better
    return better is None or (better == "up") == (z < 0)


def _explain(signals: list[str], row: np.ndarray) -> str:
    parts = [f"{METRICS[key].label} en forte {'hausse' if row[FEATURES.index(key)] > 0 else 'baisse'}"
             for key in signals[:3]]
    return "Par rapport à vos habitudes : " + ", ".join(parts)


def evaluate(matrix: pd.DataFrame) -> dict:
    """
    Il n'existe pas de « vraies » anomalies etiquetees : on en fabrique. Entrainement sur 80 % des jours,
    puis on deforme la moitie des 20 % restants (3 ou 4 ecarts-types sur 2 ou 3 metriques).
    """
    x = matrix.fillna(0.0).to_numpy(dtype=float)
    present = matrix.notna().to_numpy()
    rng = np.random.default_rng(42)
    order = rng.permutation(len(x))
    cut = int(0.8 * len(x))
    test, known = x[order[cut:]].copy(), present[order[cut:]]
    truth = np.arange(len(test)) % 2 == 0
    for i in np.flatnonzero(truth):
        columns = np.flatnonzero(known[i])
        chosen = rng.choice(columns, size=min(len(columns), int(rng.integers(2, 4))), replace=False)
        test[i, chosen] += rng.choice([-1, 1], size=len(chosen)) * rng.uniform(3, 4, size=len(chosen))
    _, found = _decide(_fit(x[order[:cut]]), test)
    true_positive = int((found & truth).sum())
    return {"evaluation": "anomalies artificielles injectées dans 20 % des jours non vus",
            "precision": round(true_positive / max(int(found.sum()), 1), 3),
            "recall": round(true_positive / max(int(truth.sum()), 1), 3)}
