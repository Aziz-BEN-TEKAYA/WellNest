"""
Reponses de l'assistant : construites avec les vraies donnees du retraite, jamais inventees.

- Habitudes (pas, sommeil, eau, bilan) : donnees deja collectees et analysees par MS7.
- Activites du jour (MS2), dossier sante (MS3), sorties (MS5) : lus en direct (sources.py).
- Pas de donnee : on le dit, et on indique la page ou la saisir. Aucun diagnostic, aucun conseil medical.
"""
from dataclasses import dataclass, field
from datetime import date, datetime

from sqlalchemy import select
from sqlalchemy.orm import Session

from .. import config
from ..catalog import METRICS
from ..models import AiRecord, DailyReport, UserBaseline
from . import safety, sources
from .intents import BY_KEY
from .model import Prediction

PAGES = {
    "accueil": "Accueil", "sante": "Ma santé", "activite": "Activité", "repas-et-eau": "Repas et eau",
    "sommeil-et-humeur": "Sommeil et humeur", "mes-proches": "Mes proches", "sorties": "Sorties et activités",
    "mon-rapport": "Mon rapport",
}
FOLLOW_UP = {
    "salutation": ["bilan_semaine", "activite_du_jour", "aide"],
    "remerciement": ["bilan_semaine", "sorties", "aide"],
    "aide": ["bilan_semaine", "activite_du_jour", "rendez_vous"],
    "bilan_semaine": ["pas", "sommeil", "eau"],
    "activite_du_jour": ["pas", "sorties", "bilan_semaine"],
    "pas": ["activite_du_jour", "eau", "bilan_semaine"],
    "sommeil": ["humeur", "bilan_semaine", "activite_du_jour"],
    "eau": ["aliments_a_eviter", "pas", "bilan_semaine"],
    "humeur": ["sorties", "proches", "activite_du_jour"],
    "aliments_a_eviter": ["eau", "traitements", "rendez_vous"],
    "traitements": ["rendez_vous", "aliments_a_eviter", "bilan_semaine"],
    "rendez_vous": ["traitements", "bilan_semaine", "sorties"],
    "sorties": ["activite_du_jour", "proches", "humeur"],
    "proches": ["sorties", "humeur", "aide"],
    "taille_texte": ["aide", "bilan_semaine", "sorties"],
}
DEFAULT_QUESTIONS = ["bilan_semaine", "activite_du_jour", "sorties", "rendez_vous"]
INTENSITY = {"LOW": "douce", "MODERATE": "modérée", "HIGH": "soutenue"}
DAYS = ["lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche"]
MONTHS = ["janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre",
          "novembre", "décembre"]


@dataclass
class Answer:
    kind: str                 # ANSWER, EMERGENCY, MEDICAL, NOT_UNDERSTOOD
    text: str
    intent: str | None = None
    confidence: float | None = None
    details: list[str] = field(default_factory=list)
    links: list[dict] = field(default_factory=list)
    suggestions: list[str] = field(default_factory=list)


@dataclass
class Context:
    user_id: str
    token: str | None
    session: Session


def questions(keys: list[str]) -> list[str]:
    return [BY_KEY[k].question for k in keys if k in BY_KEY]


def link(page: str) -> dict:
    return {"label": PAGES[page], "path": f"/{page}"}


def day_label(day: date) -> str:
    gap = (config.today() - day).days
    if gap == 0:
        return "aujourd'hui"
    if gap == 1:
        return "hier"
    return f"le {DAYS[day.weekday()]} {day.day} {MONTHS[day.month - 1]}"


def when(moment: datetime) -> str:
    hour = f"{moment.hour} h" + (f" {moment.minute:02d}" if moment.minute else "")
    return f"{DAYS[moment.weekday()]} {moment.day} {MONTHS[moment.month - 1]} à {hour}"


def _parse(value: str | None) -> datetime | None:
    try:
        return datetime.fromisoformat(value) if value else None
    except ValueError:
        return None


# ---------------------------------------------------------------- Habitudes (donnees de MS7)

def _habit(ctx: Context, key: str, page: str, missing: str) -> Answer:
    metric = METRICS[key]
    last = ctx.session.scalar(select(AiRecord).where(AiRecord.user_id == ctx.user_id, AiRecord.metric == key)
                              .order_by(AiRecord.timestamp.desc()).limit(1))
    if last is None:
        return Answer("ANSWER", missing, links=[link(page)])
    lines = []
    baseline = ctx.session.scalar(select(UserBaseline).where(UserBaseline.user_id == ctx.user_id,
                                                             UserBaseline.metric == key))
    text = f"Votre {metric.label} {day_label(last.timestamp.date())} : {metric.format(last.value)}."
    if baseline is not None and baseline.recent_mean is not None:
        recent, usual = baseline.recent_mean, baseline.mean
        lines.append(f"Ces 7 derniers jours : {metric.format(recent)} en moyenne, "
                     f"contre {metric.format(usual)} d'habitude.")
        gap = (recent - usual) / usual if usual else 0
        if abs(gap) >= metric.threshold:
            lines.append((metric.more if gap > 0 else metric.less) + ".")
        else:
            lines.append("C'est proche de vos habitudes.")
    return Answer("ANSWER", text, details=lines, links=[link(page)])


def bilan(ctx: Context) -> Answer:
    report = ctx.session.scalar(select(DailyReport).where(DailyReport.user_id == ctx.user_id)
                                .order_by(DailyReport.date.desc()).limit(1))
    if report is None:
        return Answer("ANSWER", "Je n'ai pas encore assez de données pour faire votre bilan. Continuez à noter "
                                "vos pas, vos repas et votre sommeil : il apparaîtra dans quelques jours.",
                      links=[link("accueil")])
    details = [f"Ce qui va bien : {line}" for line in report.going_well[:2]]
    details += [f"À surveiller : {line}" for line in report.to_watch[:2]]
    prefix = "" if report.date == config.today() else f"Votre dernier bilan date de {day_label(report.date)}. "
    return Answer("ANSWER", prefix + report.summary, details=details, links=[link("mon-rapport")])


# ---------------------------------------------------------------- Donnees lues en direct

async def activite(ctx: Context) -> Answer:
    data = await sources.daily_activities(ctx.user_id, ctx.token)
    activities = (data or {}).get("activities") or []
    if not activities:
        return Answer("ANSWER", "Je n'ai pas d'activité à vous proposer aujourd'hui. La page « Activité » "
                                "vous montre vos habitudes et vos objectifs.", links=[link("activite")])
    level = INTENSITY.get(data.get("maxIntensity"), "")
    details = [f"{a['name']} (intensité {INTENSITY.get(a.get('intensity'), '')})".replace(" (intensité )", "")
               for a in activities[:3]]
    text = "Voici des activités adaptées à votre forme du jour"
    text += f", d'intensité {level} au plus." if level else "."
    reasons = [r for r in data.get("reasons") or [] if r]
    if reasons:
        details.append(f"Pourquoi : {reasons[0]}")
    return Answer("ANSWER", text, details=details, links=[link("activite")])


async def aliments(ctx: Context) -> Answer:
    profile = await sources.health_profile(ctx.user_id, ctx.token)
    if not profile:
        return Answer("ANSWER", "Votre dossier santé n'est pas encore rempli. Ajoutez vos allergies dans "
                                "« Ma santé » : la page « Repas et eau » vous préviendra ensuite.",
                      links=[link("sante")])
    allergies = [a["name"] for a in profile.get("allergies") or [] if a.get("name")]
    antecedents = " ; ".join(line.strip() for line in (profile.get("antecedents") or "").splitlines() if line.strip())
    details = [f"Allergies notées : {', '.join(allergies)}." if allergies else "Aucune allergie notée."]
    if antecedents:
        details.append(f"Antécédents notés : {antecedents}.")
    text = ("D'après votre dossier, voici ce qu'il faut garder en tête pour vos repas. La page « Repas et eau » "
            "vous rappelle les plats à limiter.")
    return Answer("ANSWER", text, details=details, links=[link("repas-et-eau"), link("sante")])


async def traitements(ctx: Context) -> Answer:
    profile = await sources.health_profile(ctx.user_id, ctx.token)
    today = config.today().isoformat()
    current = [t for t in (profile or {}).get("treatments") or []
               if not t.get("endDate") or t["endDate"] >= today]
    if not current:
        return Answer("ANSWER", "Aucun traitement en cours n'est noté dans votre dossier.", links=[link("sante")])
    details = [f"{t['name']}" + (f" — {t['dosage']}" if t.get("dosage") else "") for t in current]
    return Answer("ANSWER", "Voici les traitements notés dans votre dossier. Suivez toujours l'ordonnance "
                            "de votre médecin.", details=details, links=[link("sante")])


async def rendez_vous(ctx: Context) -> Answer:
    profile = await sources.health_profile(ctx.user_id, ctx.token)
    now = config.now()
    upcoming = []
    for item in (profile or {}).get("appointments") or []:
        moment = _parse(item.get("dateTime"))
        if moment and moment >= now:
            upcoming.append((moment, item))
    upcoming.sort(key=lambda pair: pair[0])
    if not upcoming:
        return Answer("ANSWER", "Aucun rendez-vous à venir n'est noté dans votre dossier.", links=[link("sante")])
    moment, first = upcoming[0]
    who = f" — {first['doctorName']}" if first.get("doctorName") else ""
    why = f" ({first['reason']})" if first.get("reason") else ""
    details = [f"{when(m).capitalize()}" + (f" — {a['doctorName']}" if a.get("doctorName") else "")
               for m, a in upcoming[1:3]]
    return Answer("ANSWER", f"Votre prochain rendez-vous : {when(moment)}{who}{why}.",
                  details=details, links=[link("sante")])


async def sorties(ctx: Context) -> Answer:
    outings = [o for o in await sources.upcoming_outings(ctx.token) or [] if o.get("status") != "CANCELLED"]
    invitations = [p for p in await sources.my_participations(ctx.token) or []
                   if p.get("origin") == "INVITATION" and p.get("status") == "PENDING"]
    details = []
    for p in invitations[:2]:
        moment = _parse(p.get("activityStart"))
        details.append(f"Invitation : {p['activityTitle']}" + (f", {when(moment)}" if moment else ""))
    for o in outings[:3]:
        moment = _parse(o.get("startDateTime"))
        place = o.get("city") or o.get("location")
        details.append(f"{o['title']}" + (f", {when(moment)}" if moment else "") + (f", {place}" if place else ""))
    if not details:
        return Answer("ANSWER", "Aucune sortie n'est prévue pour le moment. Vous pouvez en proposer une !",
                      links=[link("sorties")])
    text = (f"Vous avez {len(invitations)} invitation(s) en attente. " if invitations else "") + \
        "Voici les prochaines sorties."
    return Answer("ANSWER", text, details=details, links=[link("sorties")])


# ---------------------------------------------------------------- Reponses fixes

def fixed(intent: str) -> Answer:
    texts = {
        "salutation": ("Bonjour ! Je suis l'assistant WellNest. Posez-moi une question sur votre semaine, "
                       "vos activités, vos rendez-vous ou vos sorties.", [], []),
        "remerciement": ("Avec plaisir ! Je reste là si vous avez une autre question.", [], []),
        "aide": ("Je peux vous aider à suivre votre bien-être, avec vos propres données :",
                 ["Le bilan de votre semaine", "Vos pas, votre sommeil et l'eau bue",
                  "Une activité adaptée à votre forme du jour", "Vos allergies, traitements et rendez-vous",
                  "Les sorties prévues et vos invitations"], []),
        "humeur": ("Je suis désolé que vous vous sentiez ainsi. Parler à un proche ou voir du monde peut faire "
                   "du bien. Si ce sentiment dure, parlez-en à votre médecin.",
                   ["Appeler un proche depuis « Mes proches »", "Rejoindre une sortie avec d'autres retraité(e)s",
                    "Noter votre humeur dans « Sommeil et humeur »"],
                   [link("mes-proches"), link("sorties"), link("sommeil-et-humeur")]),
        "proches": ("Vos proches et votre aidant sont dans la page « Mes proches » : vous y trouvez leurs "
                    "coordonnées et pouvez les inviter à une sortie.", [], [link("mes-proches")]),
        "taille_texte": ("En haut de chaque page, les boutons « A », « A+ » et « A++ » changent la taille du "
                         "texte. Votre choix est gardé pour vos prochaines visites.", [], []),
    }
    text, details, links = texts[intent]
    return Answer("ANSWER", text, details=list(details), links=list(links))


async def answer(message: str, prediction_of, ctx: Context) -> Answer:
    if safety.is_emergency(message):
        return Answer("EMERGENCY", safety.EMERGENCY_TEXT, details=list(safety.EMERGENCY_DETAILS),
                      links=[link("mes-proches")])
    if safety.is_medical_question(message):
        return Answer("MEDICAL", safety.MEDICAL_TEXT, links=[link("sante")],
                      suggestions=questions(["rendez_vous", "traitements"]))
    prediction: Prediction = prediction_of(message)
    if prediction.intent is None:
        return Answer("NOT_UNDERSTOOD", "Je n'ai pas bien compris votre question. Voici ce que je sais faire :",
                      confidence=prediction.confidence,
                      suggestions=questions(list(dict.fromkeys(prediction.alternatives + DEFAULT_QUESTIONS))[:4]))
    intent = prediction.intent
    try:
        result = await _dispatch(intent, ctx)
    except sources.Unavailable:
        result = Answer("ANSWER", "Je n'arrive pas à obtenir cette information pour le moment. Réessayez dans "
                                  "quelques minutes, ou ouvrez directement la page concernée.")
    result.intent, result.confidence = intent, prediction.confidence
    result.suggestions = questions(FOLLOW_UP.get(intent, DEFAULT_QUESTIONS))
    return result


async def _dispatch(intent: str, ctx: Context) -> Answer:
    if intent == "bilan_semaine":
        return bilan(ctx)
    if intent == "pas":
        return _habit(ctx, "daily_steps", "activite",
                      "Je n'ai pas encore vos pas. Notez-les dans la page « Activité ».")
    if intent == "sommeil":
        return _habit(ctx, "sleep_minutes", "sommeil-et-humeur",
                      "Je n'ai pas encore vos nuits. Notez-les dans la page « Sommeil et humeur ».")
    if intent == "eau":
        return _habit(ctx, "daily_water_ml", "repas-et-eau",
                      "Je n'ai pas encore l'eau que vous avez bue. Notez-la dans la page « Repas et eau ».")
    if intent == "activite_du_jour":
        return await activite(ctx)
    if intent == "aliments_a_eviter":
        return await aliments(ctx)
    if intent == "traitements":
        return await traitements(ctx)
    if intent == "rendez_vous":
        return await rendez_vous(ctx)
    if intent == "sorties":
        return await sorties(ctx)
    return fixed(intent)
