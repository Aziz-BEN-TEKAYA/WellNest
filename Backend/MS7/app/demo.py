"""
Donnees simulees, en attendant les exports des 6 microservices.

    python -m app.demo            cree 12 seniors et 90 jours de donnees, puis lance l'analyse
    python -m app.demo --clear    supprime uniquement les donnees simulees

Les rapports calcules avec ces donnees portent « simulated: true ».
"""
import argparse
from datetime import datetime, time, timedelta

import numpy as np
from sqlalchemy import delete, insert, select
from sqlalchemy.orm import Session

from . import config
from .catalog import METRICS
from .db import SessionLocal, create_tables
from .models import AiRecord, DailyReport
from .pipeline import analyse

FATIMA = "6f1c2a3e-0001-4a1b-9c1d-000000000001"  # compte « senior » du realm Keycloak de test
DAYS = 90

# (moyenne, ecart-type, pas d'une mesure tous les N jours)
ACTIVE = {"daily_steps": (6500, 800, 1), "daily_active_minutes": (75, 12, 1), "daily_sedentary_minutes": (420, 45, 1),
          "daily_water_ml": (1600, 200, 1), "daily_calories": (1900, 160, 1), "BLOOD_PRESSURE": (12.6, 0.5, 2),
          "GLYCEMIA": (0.90, 0.04, 7), "WEIGHT": (68, 0.4, 7), "sleep_minutes": (440, 30, 1),
          "mood_score": (4.1, 0.4, 1), "stress_level": (1.8, 0.4, 1), "social_interactions": (2.5, 0.8, 1)}
QUIET = {**ACTIVE, "daily_steps": (2800, 450, 1), "daily_active_minutes": (30, 7, 1),
         "daily_sedentary_minutes": (620, 50, 1), "daily_water_ml": (1200, 170, 1), "sleep_minutes": (395, 35, 1),
         "mood_score": (3.4, 0.4, 1), "stress_level": (2.5, 0.4, 1), "social_interactions": (1.0, 0.6, 1)}
BOUNDS = {"mood_score": (1, 5), "stress_level": (1, 5)}


def _values(rng: np.random.Generator, profile: dict, scenario: str) -> list[tuple[int, str, float]]:
    """(jour, metrique, valeur) ; jour 0 = il y a 90 jours, jour 89 = hier."""
    result = []
    for metric, (mean, std, every) in profile.items():
        for day in range(DAYS):
            if day % every or rng.random() < 0.04:  # 4 % d'oublis de saisie
                continue
            value = rng.normal(mean, std)
            if scenario == "fatigue" and day >= DAYS - 7:
                value *= {"daily_steps": 0.65, "sleep_minutes": 0.82, "daily_water_ml": 0.7}.get(metric, 1)
            if scenario == "progres" and day >= DAYS - 28 and metric in ("daily_steps", "daily_active_minutes"):
                value *= 1 + 0.5 * (day - (DAYS - 28)) / 28
            if scenario == "journee" and day == DAYS - 1:
                value *= {"daily_steps": 0.15, "daily_active_minutes": 0.1, "sleep_minutes": 0.5,
                          "daily_sedentary_minutes": 1.7}.get(metric, 1)
            low, high = BOUNDS.get(metric, (0, float("inf")))
            result.append((day, metric, round(float(np.clip(value, low, high)), 2)))
    return result


def clear(session: Session) -> None:
    users = list(session.scalars(select(AiRecord.user_id).where(AiRecord.demo).distinct()))
    session.execute(delete(AiRecord).where(AiRecord.demo))
    for report in session.scalars(select(DailyReport).where(DailyReport.user_id.in_(users), DailyReport.simulated)):
        session.delete(report)
    session.flush()


def seed(session: Session) -> int:
    """Ne touche jamais aux vraies donnees : un domaine deja alimente par un microservice est laisse tel quel."""
    clear(session)
    real = set(session.execute(select(AiRecord.user_id, AiRecord.domain).distinct()).tuples())
    rng = np.random.default_rng(7)
    first = config.today() - timedelta(days=DAYS)
    people = [(FATIMA, ACTIVE, "fatigue")]
    scenarios = ["stable", "progres", "journee", "stable", "fatigue", "stable"]
    people += [(f"demo-{n:02d}", ACTIVE if n % 2 else QUIET, scenarios[n % 6]) for n in range(1, 12)]
    rows = []
    for user, base, scenario in people:
        # Chaque senior a ses propres habitudes, autour du profil
        profile = {m: (mean * rng.uniform(0.93, 1.07), std, every) for m, (mean, std, every) in base.items()}
        for day, metric, value in _values(rng, profile, scenario):
            domain = METRICS[metric].domain.value
            if (user, domain) not in real:
                rows.append(dict(user_id=user, timestamp=datetime.combine(first + timedelta(days=day), time()),
                                 domain=domain, metric=metric, value=value, unit=METRICS[metric].unit or None,
                                 source="SYNTHETIC", quality="COMPLETE", demo=True))
    if rows:
        session.execute(insert(AiRecord), rows)
    session.flush()
    return len(rows)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Données simulées de l'AI Engine")
    parser.add_argument("--clear", action="store_true", help="supprimer les données simulées")
    arguments = parser.parse_args()
    create_tables()
    with SessionLocal() as db:
        if arguments.clear:
            clear(db)
            print("Données simulées supprimées.")
        else:
            print(f"{seed(db)} mesures simulées créées.")
        analyse(db)  # commit
        print("Analyse terminée.")
