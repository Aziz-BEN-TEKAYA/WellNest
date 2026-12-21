"""
Catalogue des metriques comprises par l'AI Engine.

Pour brancher une nouvelle metrique : l'exporter dans GET .../export/ai de son microservice,
puis ajouter UNE ligne ici. Une metrique inconnue est enregistree mais pas analysee.
"""
from dataclasses import dataclass

from .models import Domain


@dataclass(frozen=True)
class Metric:
    key: str
    domain: Domain
    label: str          # « votre ... »
    kind: str           # mise en forme : integer, duration, water, decimal, score
    unit: str
    better: str | None  # "up" = plus haut est mieux, "down" = plus bas est mieux, None = la stabilite compte
    more: str           # phrase si la valeur monte
    less: str           # phrase si la valeur baisse
    aggregate: str = "mean"            # plusieurs valeurs le meme jour : mean ou sum
    threshold: float = 0.15            # ecart relatif minimal pour en parler
    plural: bool = False                # accord du label
    comfort: tuple[float, float] | None = None  # en dehors : jamais range dans « ce qui va bien »

    @property
    def subject(self) -> str:
        """« Votre sommeil est », « Vos contacts avec vos proches sont »"""
        return f"Vos {self.label} sont" if self.plural else f"Votre {self.label} est"

    def format(self, value: float) -> str:
        if self.kind == "duration":
            hours, minutes = divmod(round(value), 60)
            return f"{hours} h {minutes:02d}" if hours else f"{minutes} min"
        if self.kind == "water":
            return f"{value / 1000:.1f} L".replace(".", ",")
        if self.kind == "integer":
            rounded = round(value, -2) if abs(value) >= 1000 else round(value)
            return f"{rounded:,.0f}".replace(",", " ") + (f" {self.unit}" if self.unit else "")
        if self.kind == "score":
            return f"{value:.1f}/5".replace(".", ",")
        return f"{value:.1f}".replace(".", ",") + (f" {self.unit}" if self.unit else "")


_ALL = [
    # MS2 Activite physique
    Metric("daily_steps", Domain.ACTIVITY, "nombre de pas", "integer", "pas", "up",
           "Vous avez marché davantage cette semaine", "Vous avez un peu moins marché cette semaine"),
    Metric("daily_active_minutes", Domain.ACTIVITY, "temps d'activité", "duration", "", "up",
           "Vous avez bougé plus longtemps cette semaine", "Vous avez bougé un peu moins longtemps cette semaine",
           threshold=0.20),
    Metric("daily_sedentary_minutes", Domain.ACTIVITY, "temps assis", "duration", "", "down",
           "Vous êtes resté(e) assis(e) plus longtemps cette semaine",
           "Vous êtes resté(e) moins longtemps assis(e) cette semaine"),
    # MS1 Nutrition
    Metric("daily_water_ml", Domain.NUTRITION, "quantité d'eau", "water", "ml", "up",
           "Vous avez bu davantage cette semaine", "Vous avez bu un peu moins cette semaine",
           comfort=(1000, 4000)),
    Metric("daily_calories", Domain.NUTRITION, "alimentation", "integer", "kcal", None,
           "Vous avez mangé un peu plus que d'habitude", "Vous avez mangé un peu moins que d'habitude",
           threshold=0.20),
    # MS3 Profil sante (memes reperes que MS3 pour « a surveiller »)
    Metric("BLOOD_PRESSURE", Domain.HEALTH, "tension", "decimal", "", None,
           "Votre tension est plus haute que d'habitude", "Votre tension est plus basse que d'habitude",
           threshold=0.08, comfort=(9, 14)),
    Metric("GLYCEMIA", Domain.HEALTH, "glycémie", "decimal", "g/L", None,
           "Votre glycémie est plus haute que d'habitude", "Votre glycémie est plus basse que d'habitude",
           threshold=0.12, comfort=(0.70, 1.00)),
    Metric("WEIGHT", Domain.HEALTH, "poids", "decimal", "kg", None,
           "Votre poids a un peu augmenté", "Votre poids a un peu baissé", threshold=0.02),
    # MS4 Sommeil et bien-etre
    Metric("sleep_minutes", Domain.SLEEP, "sommeil", "duration", "", "up",
           "Vous avez dormi plus longtemps cette semaine", "Vous avez un peu moins dormi cette semaine",
           threshold=0.10, comfort=(360, 600)),
    Metric("mood_score", Domain.SLEEP, "humeur", "score", "", "up",
           "Votre moral est meilleur que d'habitude", "Votre moral est un peu plus bas que d'habitude",
           comfort=(3, 5)),
    Metric("stress_level", Domain.SLEEP, "niveau de stress", "score", "", "down",
           "Vous semblez un peu plus stressé(e) que d'habitude", "Vous êtes moins stressé(e) que d'habitude",
           comfort=(1, 3)),
    # MS5 Accompagnement et vie sociale
    Metric("social_interactions", Domain.SOCIAL, "contacts avec vos proches", "decimal", "par jour", "up",
           "Vous avez eu plus d'échanges avec vos proches", "Vous avez eu un peu moins d'échanges avec vos proches",
           aggregate="sum", threshold=0.30, plural=True),
]

METRICS: dict[str, Metric] = {m.key: m for m in _ALL}
