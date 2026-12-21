"""Profils de comportement : K-Means sur la moyenne des 28 derniers jours de chaque senior."""
import numpy as np
import pandas as pd
from sklearn.cluster import KMeans
from sklearn.metrics import silhouette_score
from sklearn.preprocessing import StandardScaler

from ..catalog import METRICS
from .series import MIN_BASELINE_DAYS

MIN_USERS = 6


def cluster(tables: dict[str, pd.DataFrame]) -> tuple[dict[str, tuple[int, str]], dict]:
    rows = {}
    for user, table in tables.items():
        window = table.tail(28)
        # Le poids, la tension et la glycemie ne decrivent pas un comportement
        rows[user] = window.mean().where(window.notna().sum() >= MIN_BASELINE_DAYS)
    profile = pd.DataFrame(rows).T
    profile = profile[[c for c in profile.columns if METRICS[c].better is not None]]
    profile = profile.loc[:, profile.notna().mean() >= 0.8].dropna()
    if len(profile) < MIN_USERS or profile.shape[1] < 2:
        return {}, {"trained": False, "users": len(profile), "requiredUsers": MIN_USERS}

    x = StandardScaler().fit_transform(profile)
    best = None
    for k in range(2, min(5, len(profile))):
        model = KMeans(n_clusters=k, n_init=10, random_state=42).fit(x)
        if len(set(model.labels_)) < 2:
            continue
        quality = silhouette_score(x, model.labels_)
        if best is None or quality > best[0]:
            best = (quality, model)
    if best is None:
        return {}, {"trained": False, "users": len(profile), "reason": "profils identiques"}
    quality, model = best
    labels = [_label(center, list(profile.columns)) for center in model.cluster_centers_]
    return ({user: (int(c), labels[c]) for user, c in zip(profile.index, model.labels_)},
            {"trained": True, "users": len(profile), "clusters": int(model.n_clusters),
             "silhouette": round(float(quality), 3), "features": list(profile.columns), "labels": labels})


def _label(center: np.ndarray, columns: list[str]) -> str:
    """Nom lisible, d'apres les 2 traits qui distinguent le plus ce groupe des autres."""
    order = np.argsort(-np.abs(center))
    traits = [f"{METRICS[columns[i]].label} {'au-dessus' if center[i] > 0 else 'en dessous'} de la moyenne du groupe"
              for i in order[:2] if abs(center[i]) >= 0.3]
    return "Profil : " + " ; ".join(traits) if traits else "Profil : proche de la moyenne"
