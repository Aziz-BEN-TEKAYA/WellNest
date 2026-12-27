"""Endpoints de l'assistant du retraite (base /api/v1/ai)."""
from functools import lru_cache

from fastapi import APIRouter, Depends, Request
from pydantic import Field
from sqlalchemy.orm import Session

from ..db import get_session
from ..routes import Dto
from ..security import require_access
from . import answers
from .intents import INTENTS
from .model import evaluate, model

router = APIRouter(prefix="/api/v1/ai", tags=["6. Assistant du retraité"])
STARTERS = ["bilan_semaine", "activite_du_jour", "sorties", "rendez_vous", "aliments_a_eviter", "eau"]


class QuestionDto(Dto):
    message: str = Field(min_length=1, max_length=300, examples=["Combien de pas ai-je faits ?"])


class LinkDto(Dto):
    label: str
    path: str


class AssistantReplyDto(Dto):
    kind: str = Field(description="ANSWER, EMERGENCY (numéros d'urgence), MEDICAL (renvoi au médecin) "
                                  "ou NOT_UNDERSTOOD")
    text: str
    intent: str | None
    confidence: float | None = Field(description="Probabilité donnée par le modèle à l'intention retenue")
    details: list[str]
    links: list[LinkDto]
    suggestions: list[str]


@router.post("/users/{user_id}/assistant", response_model=AssistantReplyDto,
             summary="Poser une question à l'assistant (réponse construite avec les données du retraité)")
async def ask(question: QuestionDto, request: Request, user_id: str = Depends(require_access),
              session: Session = Depends(get_session)):
    """La question n'est pas enregistrée. Urgences et questions médicales sont filtrées avant le modèle."""
    header = request.headers.get("Authorization", "")
    token = header[7:] if header.lower().startswith("bearer ") else None
    context = answers.Context(user_id=user_id, token=token, session=session)
    reply = await answers.answer(question.message.strip(), model().predict, context)
    return AssistantReplyDto(kind=reply.kind, text=reply.text, intent=reply.intent, confidence=reply.confidence,
                             details=reply.details, links=[LinkDto(**link) for link in reply.links],
                             suggestions=reply.suggestions)


@router.get("/assistant/questions", response_model=list[str], summary="Questions toutes prêtes à proposer")
def starter_questions():
    by_key = {intent.key: intent for intent in INTENTS}
    return [by_key[key].question for key in STARTERS]


@lru_cache(maxsize=1)
def _scores() -> dict:
    return evaluate()


@router.get("/assistant/model", summary="Scores du modèle de compréhension (validation croisée)")
def model_scores():
    """Aucune donnée personnelle : seulement les phrases d'entraînement et les scores obtenus."""
    return _scores()
