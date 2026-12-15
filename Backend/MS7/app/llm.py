"""
IA locale (Ollama) : reformule le resume du rapport en deux ou trois phrases chaleureuses.

- Les donnees de sante ne quittent pas la machine (aucun service externe).
- Le modele ne decide de rien : il recoit les faits deja calcules et les reformule.
- Garde-fous (is_safe) : un nombre invente ou un mot medical -> on garde la phrase des regles.
- Ollama absent : MS7 fonctionne normalement.
"""
import asyncio
import logging
import re

import httpx
from sqlalchemy import select

from . import config
from .config import settings
from .db import SessionLocal
from .models import DailyReport

log = logging.getLogger("ms7.llm")

SYSTEM = ("Tu écris à une personne âgée, en français, avec des mots simples et chaleureux. "
          "Résume les faits donnés en 2 ou 3 phrases courtes, en la vouvoyant. "
          "N'ajoute aucun fait, aucun chiffre, aucun conseil médical, aucun diagnostic. "
          "Pas de liste, pas de titre, pas d'emoji.")
FORBIDDEN = re.compile(
    r"diagnos|maladi|patholog|urgen|grave|danger|hypertens|hypotens|diab[eè]t|d[ée]press|traitement|m[ée]dicament"
    r"|d[ée]shydrat|insomni|infarct|\bavc\b|\bchut", re.IGNORECASE)
NUMBER = re.compile(r"\d+(?:,\d+)?")
THOUSANDS = re.compile(r"(?<=\d)[\s  ](?=\d{3}\b)")
_busy = asyncio.Lock()


def _numbers(text: str) -> set[str]:
    return set(NUMBER.findall(re.sub(r"(?<=\d)\.(?=\d)", ",", THOUSANDS.sub("", text))))


def is_safe(text: str, facts: str) -> bool:
    return (30 <= len(text) <= 600 and not FORBIDDEN.search(text) and "\n-" not in text
            and _numbers(text) <= _numbers(facts))


async def _rewrite(client: httpx.AsyncClient, facts: str) -> str | None:
    response = await client.post(f"{settings.llm_url}/api/chat", json={
        "model": settings.llm_model, "stream": False, "options": {"temperature": 0.3, "num_predict": 200},
        "messages": [{"role": "system", "content": SYSTEM}, {"role": "user", "content": facts}]})
    response.raise_for_status()
    text = response.json()["message"]["content"].strip()
    if is_safe(text, facts):
        return text
    log.warning("Texte de l'IA locale refusé par les garde-fous")
    return None


async def available(client: httpx.AsyncClient) -> bool:
    try:
        tags = await client.get(f"{settings.llm_url}/api/tags", timeout=2)
        return any(m["name"].startswith(settings.llm_model) for m in tags.json()["models"])
    except (httpx.HTTPError, KeyError, ValueError):
        return False


async def improve_summaries() -> None:
    if not settings.llm_enabled or _busy.locked():
        return
    async with _busy, httpx.AsyncClient(timeout=120) as client:
        if not await available(client):
            log.info("IA locale absente (Ollama, modèle %s) : résumés rédigés par les règles", settings.llm_model)
            return
        with SessionLocal() as session:
            reports = session.scalars(select(DailyReport).where(
                DailyReport.date == config.today(), DailyReport.generated_by == "RULES")).all()
        for report in reports:
            if not report.going_well and not report.to_watch:
                continue
            facts = "\n".join(["Ce qui va bien :", *(report.going_well or ["rien de particulier"]),
                               "À surveiller doucement :", *(report.to_watch or ["rien"])])
            try:
                text = await _rewrite(client, facts)
            except (httpx.HTTPError, KeyError, ValueError) as error:
                log.warning("IA locale en erreur : %r", error)
                return
            if text:
                _save(report, text)


def _save(report: DailyReport, text: str) -> None:
    """Enregistre seulement si une nouvelle analyse n'a pas change les faits entre-temps."""
    with SessionLocal() as session:
        current = session.get(DailyReport, report.id)
        if current and (current.going_well, current.to_watch) == (report.going_well, report.to_watch):
            current.summary, current.generated_by = text, "LOCAL_LLM"
            session.commit()
