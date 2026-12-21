"""Regles d'analyse, sans base ni reseau."""
from datetime import date, timedelta

import numpy as np
import pandas as pd

from app.analysis import anomalies, clusters, habits, report
from app.catalog import METRICS
from app.llm import is_safe
from app.models import TrendDirection

TODAY = date(2026, 12, 15)


def table(days=60, **metrics):
    index = pd.date_range(end=pd.Timestamp(TODAY - timedelta(days=1)), periods=days)
    return pd.DataFrame({k: np.asarray(v, dtype=float) for k, v in metrics.items()}, index=index)


def noisy(mean, std, days=60, seed=0):
    return np.random.default_rng(seed).normal(mean, std, days)


def build(data):
    return report.build(habits.habits(data), habits.trends(data), None)


def test_baisse_des_pas_signalee_avec_les_chiffres():
    steps = np.full(60, 5000.0)
    steps[-7:] = 3000
    result = build(table(daily_steps=steps))
    assert result.to_watch == ["Vous avez un peu moins marché cette semaine : 3 000 pas au lieu de 5 000 pas."]
    assert "activités recommandées" in result.ideas[0].message


def test_absence_de_donnees_recentes_nest_pas_une_baisse():
    steps = noisy(5000, 300)
    steps[-7:] = np.nan
    result = build(table(daily_steps=steps))
    assert result.going_well == [] and result.to_watch == []
    assert "pas encore assez de données" in result.summary


def test_une_tension_stable_mais_haute_ne_va_pas_dans_ce_qui_va_bien():
    result = build(table(BLOOD_PRESSURE=noisy(16, 0.2)))
    assert result.going_well == []
    assert "Parlez-en à votre médecin" in result.to_watch[0]


def test_une_variation_habituelle_pour_ce_senior_nest_pas_signalee():
    steps = np.tile([2000.0, 8000.0], 30)  # tres irregulier : la moyenne de la semaine bouge peu par rapport a ca
    steps[-7:] = 4000
    assert build(table(daily_steps=steps)).to_watch == []


def test_tendance():
    metric = METRICS["daily_steps"]
    rising = pd.Series(np.linspace(3000, 6000, 28))
    found = habits.trend(rising, metric)
    assert found.direction == TrendDirection.UP and found.predicted > 6500
    assert habits.trend(pd.Series(noisy(5000, 400, 28)), metric).direction == TrendDirection.STABLE
    assert habits.trend(pd.Series([5000.0] * 5), metric) is None


def test_anomalie_detectee_et_expliquee():
    tables = {f"u{i}": table(daily_steps=noisy(5000, 400, seed=i), sleep_minutes=noisy(430, 25, seed=i + 50),
                             daily_water_ml=noisy(1500, 100, seed=i + 90)) for i in range(4)}
    tables["u0"].iloc[-1] = [500, 200, 1500]
    results, metrics = anomalies.detect(tables)
    last = next(r for r in results if r.user_id == "u0" and r.day == TODAY - timedelta(days=1))
    assert last.is_anomaly and last.unfavourable == 2
    assert "nombre de pas en forte baisse" in last.explanation and "sommeil en forte baisse" in last.explanation
    assert metrics["precision"] > 0.8


def test_pas_de_modele_sans_assez_de_donnees():
    results, metrics = anomalies.detect({"u": table(days=10, daily_steps=noisy(5000, 1, 10))})
    assert results == [] and metrics["trained"] is False
    assert clusters.cluster({})[0] == {}


def test_deux_profils_bien_separes():
    tables = {f"u{i}": table(daily_steps=noisy(8000 if i < 4 else 2000, 200, seed=i),
                             sleep_minutes=noisy(450 if i < 4 else 380, 10, seed=i)) for i in range(8)}
    groups, metrics = clusters.cluster(tables)
    assert metrics["clusters"] == 2
    assert len({groups[f"u{i}"][0] for i in range(4)}) == 1 and groups["u0"][0] != groups["u7"][0]


def test_garde_fous_de_l_ia_locale():
    facts = "Vous avez un peu moins marché cette semaine : 4 200 pas au lieu de 6 400 pas."
    assert is_safe("Vous avez un peu moins marché cette semaine, environ 4200 pas par jour.", facts)
    assert not is_safe("Vous avez un peu moins marché cette semaine, environ 3 900 pas par jour.", facts)
    assert not is_safe("Vous marchez moins, cela peut être le signe d'une dépression.", facts)
