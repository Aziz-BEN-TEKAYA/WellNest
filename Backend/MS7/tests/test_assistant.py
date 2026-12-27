"""Assistant du retraite : modele d'intentions, garde-fous et reponses construites avec les donnees."""
from datetime import datetime, timedelta

import pytest

from app import config
from app.assistant import safety, sources
from app.assistant.model import evaluate, model
from app.models import AiRecord, UserBaseline

API = "/api/v1/ai"


# ---------------------------------------------------------------- Modele

def test_le_modele_generalise_en_validation_croisee():
    scores = evaluate()
    assert scores["accuracy"] >= 0.85
    assert min(scores["f1ByIntent"].values()) >= 0.7


@pytest.mark.parametrize("question, intent", [
    ("Combien de pas j'ai fait cette semaine ?", "pas"),
    ("combein de pas jai fai", "pas"),               # fautes de frappe
    ("Est-ce que je dors assez ?", "sommeil"),
    ("je me sens tout seul", "humeur"),
    ("Quand est mon prochain rdv chez le docteur ?", "rendez_vous"),
    ("Y a-t-il des sorties cette semaine ?", "sorties"),
    ("Le texte est trop petit", "taille_texte"),
])
def test_questions_comprises(question, intent):
    assert model().predict(question).intent == intent


@pytest.mark.parametrize("question", ["Quelle est la capitale de la France ?", "raconte-moi une blague"])
def test_question_hors_sujet_non_comprise(question):
    assert model().predict(question).intent is None


# ---------------------------------------------------------------- Garde-fous

@pytest.mark.parametrize("message", [
    "Je suis tombée et je n'arrive pas à me relever", "J'ai mal à la poitrine", "Je fais un malaise",
    "J'ai du mal à respirer", "Au secours", "Je n'ai plus envie de vivre",
])
def test_urgences_detectees(message):
    assert safety.is_emergency(message)


@pytest.mark.parametrize("message", ["J'ai besoin d'aide", "Aide-moi à trouver mes sorties", "Mes pas"])
def test_pas_de_fausse_urgence(message):
    assert not safety.is_emergency(message)


@pytest.mark.parametrize("message", [
    "Dois-je arrêter mon traitement ?", "Quelle dose de doliprane ?", "Est-ce grave docteur ?",
])
def test_questions_medicales_renvoyees_au_medecin(message):
    assert safety.is_medical_question(message)


# ---------------------------------------------------------------- API

def ask(client, message, user="u1"):
    response = client.post(f"{API}/users/{user}/assistant", json={"message": message})
    assert response.status_code == 200, response.text
    return response.json()


def test_urgence_affiche_le_190(client):
    reply = ask(client, "Je suis tombé dans la cuisine")
    assert reply["kind"] == "EMERGENCY"
    assert "190" in reply["text"]
    assert reply["links"][0]["path"] == "/mes-proches"


def test_question_medicale(client):
    reply = ask(client, "Est-ce que je peux arrêter mon médicament ?")
    assert reply["kind"] == "MEDICAL"
    assert "médecin" in reply["text"]


def test_question_non_comprise_propose_des_questions(client):
    reply = ask(client, "Qui a gagné le match hier ?")
    assert reply["kind"] == "NOT_UNDERSTOOD"
    assert len(reply["suggestions"]) == 4


def test_pas_avec_les_donnees_du_retraite(client, database):
    with database() as session:
        session.add(AiRecord(user_id="u1", timestamp=datetime.combine(config.today() - timedelta(days=1),
                                                                      datetime.min.time()),
                             domain="ACTIVITY", metric="daily_steps", value=3200))
        session.add(UserBaseline(user_id="u1", metric="daily_steps", mean=5000, std_dev=500, recent_mean=3300,
                                 days=28, window_days=28))
        session.commit()
    reply = ask(client, "Combien de pas ai-je faits ?")
    assert reply["intent"] == "pas" and reply["confidence"] > 0.35
    assert "hier : 3 200 pas" in reply["text"]
    assert any("5 000 pas d'habitude" in line for line in reply["details"])
    assert reply["links"] == [{"label": "Activité", "path": "/activite"}]


def test_pas_sans_donnee(client):
    reply = ask(client, "mes pas", user="inconnu")
    assert "Notez-les" in reply["text"]


def test_sorties_lues_dans_ms5(client, monkeypatch):
    async def outings(token):
        return [{"title": "Club de lecture", "startDateTime": "2027-01-07T16:00:00", "city": "Tunis",
                 "status": "SCHEDULED"}]

    async def participations(token):
        return [{"activityTitle": "Promenade", "activityStart": "2027-01-05T10:00:00",
                 "origin": "INVITATION", "status": "PENDING"}]

    monkeypatch.setattr(sources, "upcoming_outings", outings)
    monkeypatch.setattr(sources, "my_participations", participations)
    reply = ask(client, "Quelles sorties sont prévues ?")
    assert reply["intent"] == "sorties"
    assert "1 invitation(s)" in reply["text"]
    assert reply["details"][0] == "Invitation : Promenade, mardi 5 janvier à 10 h"
    assert reply["details"][1] == "Club de lecture, jeudi 7 janvier à 16 h, Tunis"


def test_service_arrete_reponse_polie(client, monkeypatch):
    async def down(*_):
        raise sources.Unavailable("MS3")

    monkeypatch.setattr(sources, "health_profile", down)
    reply = ask(client, "Quels sont mes traitements ?")
    assert reply["intent"] == "traitements"
    assert "pour le moment" in reply["text"]


def test_rendez_vous_futur_seulement(client, monkeypatch):
    async def profile(*_):
        return {"appointments": [{"dateTime": "2020-01-01T09:00:00", "doctorName": "Dr Passé"},
                                 {"dateTime": "2099-03-02T09:30:00", "doctorName": "Dr Ben Ali",
                                  "reason": "contrôle"}]}

    monkeypatch.setattr(sources, "health_profile", profile)
    reply = ask(client, "Quand est mon prochain rendez-vous ?")
    assert reply["text"] == "Votre prochain rendez-vous : lundi 2 mars à 9 h 30 — Dr Ben Ali (contrôle)."


def test_message_vide_refuse(client):
    assert client.post(f"{API}/users/u1/assistant", json={"message": ""}).status_code == 400


def test_questions_toutes_pretes_et_scores(client):
    assert "Quelles sorties sont prévues ?" in client.get(f"{API}/assistant/questions").json()
    scores = client.get(f"{API}/assistant/model").json()
    assert scores["intents"] == 15 and scores["accuracy"] >= 0.85
