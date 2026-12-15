"""
Rapport du jour et conseils, en langage simple.

Regles de redaction (document de repartition) :
- jamais de diagnostic ni d'urgence : on compare le senior a SES habitudes ;
- pas assez de donnees = on n'en parle pas ;
- MS7 ne prescrit pas d'exercice : il renvoie vers les activites recommandees du jour
  (MS2 tient compte des restrictions et du profil sante).
"""
from dataclasses import dataclass, field

from ..models import Domain, TrendDirection
from .anomalies import DayResult
from .habits import Habit, Trend

LIMITS_NOTE = ("Ce rapport compare vos derniers jours à vos habitudes. Ce n'est pas un avis médical : "
               "en cas de doute, parlez-en à votre médecin.")
MAX_LINES, MAX_IDEAS = 4, 3


@dataclass
class Idea:
    domain: Domain
    message: str
    reason: str


@dataclass
class Report:
    going_well: list[str] = field(default_factory=list)
    to_watch: list[str] = field(default_factory=list)
    ideas: list[Idea] = field(default_factory=list)
    summary: str = ""


def _comparison(h: Habit) -> str:
    return f"{h.metric.format(h.recent)} au lieu de {h.metric.format(h.mean)}"


def _comfort_line(h: Habit) -> str:
    key, value = h.metric.key, h.metric.format(h.recent)
    if h.metric.domain == Domain.HEALTH:
        return f"{h.metric.subject} de {value} en moyenne cette semaine. Parlez-en à votre médecin."
    if key == "daily_water_ml":
        return f"Vous buvez {value} par jour en moyenne."
    if key == "sleep_minutes":
        return f"Vous dormez {value} par nuit en moyenne."
    return f"{h.metric.subject} de {value} en moyenne cette semaine."


def build(habits: list[Habit], trends: dict[str, Trend], yesterday: DayResult | None) -> Report:
    report = Report()
    watched: dict[str, str] = {}  # metrique -> raison

    def watch(h: Habit, line: str) -> None:
        report.to_watch.append(line)
        watched[h.metric.key] = line

    # Les ecarts les plus marques d'abord
    for h in sorted(habits, key=lambda h: -abs(h.relative_change) / h.metric.threshold):
        if h.recent is None:
            continue
        phrase = h.metric.more if h.recent > h.mean else h.metric.less
        slope = trends.get(h.metric.key)
        if h.favourable and not h.out_of_comfort:
            report.going_well.append(f"{phrase} : {_comparison(h)}.")
        elif h.changed and not h.favourable:
            watch(h, f"{phrase} : {_comparison(h)}.")
        elif h.out_of_comfort:
            watch(h, _comfort_line(h))
        elif slope and slope.direction != TrendDirection.STABLE and (
                h.metric.better is None or (h.metric.better == "up") == (slope.direction == TrendDirection.DOWN)):
            way = "hausse" if slope.direction == TrendDirection.UP else "baisse"
            watch(h, f"{h.metric.subject} en légère {way} depuis quelques semaines.")
        else:
            report.going_well.append(f"{h.metric.subject} stable{'s' if h.metric.plural else ''} : "
                                     f"{h.metric.format(h.recent)} en moyenne.")

    if yesterday and yesterday.is_anomaly and yesterday.unfavourable >= 2:
        report.to_watch.insert(0, "Hier, plusieurs de vos habitudes ont changé en même temps. "
                                  "Si vous ne vous sentez pas comme d'habitude, parlez-en à un proche.")

    report.ideas = _ideas(watched)[:MAX_IDEAS]
    report.summary = _summary(report)
    report.going_well = report.going_well[:MAX_LINES]
    report.to_watch = report.to_watch[:MAX_LINES]
    return report


def _ideas(watched: dict[str, str]) -> list[Idea]:
    """Moteur de conseils : d'abord les conseils CROISES entre domaines, puis un conseil par domaine."""
    ideas: list[Idea] = []

    def add(domain: Domain, message: str, *keys: str) -> None:
        ideas.append(Idea(domain, message, " ".join(watched[k] for k in keys)))

    def has(*keys: str) -> bool:
        return all(k in watched for k in keys)

    move = next((k for k in ("daily_steps", "daily_active_minutes") if k in watched), None)

    if move and has("sleep_minutes"):
        add(Domain.ACTIVITY, "Une petite sortie à la lumière du jour, choisie dans vos activités recommandées : "
                             "bouger en journée aide souvent à mieux dormir.", move, "sleep_minutes")
    if has("mood_score", "social_interactions"):
        add(Domain.SOCIAL, "Pourquoi ne pas appeler un proche cet après-midi ?", "mood_score", "social_interactions")
    if has("stress_level", "sleep_minutes"):
        add(Domain.SLEEP, "Un moment calme avant le coucher : musique douce ou respiration lente.",
            "stress_level", "sleep_minutes")

    used = {i.domain for i in ideas}
    simple = [
        (Domain.HEALTH, ("BLOOD_PRESSURE", "GLYCEMIA", "WEIGHT"),
         "Notez vos mesures et montrez-les à votre médecin au prochain rendez-vous."),
        (Domain.NUTRITION, ("daily_water_ml",),
         "Un verre d'eau à chaque repas, sauf si votre médecin vous a demandé de limiter les boissons."),
        (Domain.ACTIVITY, ("daily_steps", "daily_active_minutes"),
         "Choisissez une des activités recommandées du jour dans « Mon activité »."),
        (Domain.ACTIVITY, ("daily_sedentary_minutes",),
         "Levez-vous quelques minutes toutes les heures, à votre rythme."),
        (Domain.SLEEP, ("sleep_minutes",), "Essayez de vous coucher à la même heure chaque soir."),
        (Domain.SLEEP, ("mood_score", "stress_level"), "Prenez un moment pour une activité qui vous fait plaisir."),
        (Domain.SOCIAL, ("social_interactions",), "Un petit appel à un ami ou à la famille ?"),
        (Domain.NUTRITION, ("daily_calories",), "Gardez des repas réguliers, même légers."),
    ]
    for domain, keys, message in simple:
        key = next((k for k in keys if k in watched), None)
        if key and domain not in used:
            add(domain, message, key)
            used.add(domain)
    if not ideas:
        ideas.append(Idea(Domain.ACTIVITY, "Continuez à votre rythme : regardez les activités recommandées du jour.",
                          "Aucun changement à signaler dans vos habitudes."))
    return ideas


def _summary(report: Report) -> str:
    if not report.going_well and not report.to_watch:
        return "Nous n'avons pas encore assez de données pour parler de vos habitudes."
    if not report.to_watch:
        return "Tout va comme d'habitude ces derniers jours. Continuez ainsi !"
    count = len(report.to_watch)
    points = "Un point mérite" if count == 1 else f"{count} points méritent"
    start = "Plusieurs habitudes vont bien. " if len(report.going_well) >= 2 else ""
    return f"{start}{points} un peu d'attention cette semaine."
