"""API de bout en bout : microservices simules, vraie base (SQLite temporaire), vraie analyse."""
import time
from datetime import datetime, timedelta, timezone

import httpx
import jwt
import pytest
from cryptography.hazmat.primitives.asymmetric import rsa
from sqlalchemy import func, select

from app import collector as module
from app import config, demo, events, main, security
from app.models import AiRecord
from app.pipeline import analyse

API = "/api/v1/ai"


def steps_export(user="u1", recent=3000, days=40):
    start = config.today() - timedelta(days=days)
    return [{"userId": user, "timestamp": f"{start + timedelta(days=d)}T00:00:00", "metric": "daily_steps",
             "value": recent if d >= days - 7 else 5000, "unit": "steps", "source": "MANUAL", "quality": "COMPLETE"}
            for d in range(days)]


@pytest.fixture
def services(monkeypatch):
    """Reponses des microservices par port ; absent = service arrete."""
    answers = {8082: (200, steps_export())}

    def handler(request):
        if request.url.port not in answers:
            raise httpx.ConnectError("arrêté")
        status, body = answers[request.url.port]
        return httpx.Response(status, json=body)

    original = httpx.AsyncClient
    monkeypatch.setattr(module.httpx, "AsyncClient",
                        lambda **kw: original(transport=httpx.MockTransport(handler), **kw))
    return answers


def sync(client):
    response = client.post(f"{API}/sync")
    assert response.status_code == 202
    for _ in range(200):
        job = client.get(f"{API}/sync/{response.json()['id']}").json()
        if job["status"] != "RUNNING":
            return job
        time.sleep(0.05)
    pytest.fail("collecte jamais terminée")


def test_collecte_partielle_puis_rapport(client, services):
    services[8084] = (404, {})
    job = sync(client)
    assert job["status"] == "PARTIAL" and job["recordsImported"] == 40
    assert job["sources"]["MS2"]["status"] == "OK"
    assert job["sources"]["MS4"]["status"] == "NOT_AVAILABLE"
    assert job["sources"]["MS1"]["status"] == "UNREACHABLE"
    report = client.get(f"{API}/users/u1/daily-report").json()
    assert report["toWatch"] == ["Vous avez un peu moins marché cette semaine : 3 000 pas au lieu de 5 000 pas."]
    assert report["simulated"] is False and report["generatedBy"] == "RULES"
    assert client.get(f"{API}/users/u1/recommendations").json()[0]["domain"] == "ACTIVITY"
    assert client.get(f"{API}/users/u1/baseline").json()[0]["recentMean"] == 3000


def test_une_panne_garde_les_donnees_et_une_suppression_est_suivie(client, services, database):
    sync(client)
    del services[8082]
    assert sync(client)["status"] == "FAILED"
    with database() as session:
        assert session.scalar(select(func.count(AiRecord.id))) == 40
    services[8082] = (200, steps_export()[:10])
    sync(client)
    with database() as session:
        assert session.scalar(select(func.count(AiRecord.id))) == 10


def test_enregistrements_invalides_rejetes(client, services):
    bad = [{"userId": "u1", "timestamp": "hier", "metric": "daily_steps", "value": 1},
           {"userId": "u1", "timestamp": "2026-12-01T00:00:00", "metric": "daily_steps", "value": None}]
    services[8082] = (200, steps_export() + bad)
    assert sync(client)["sources"]["MS2"]["rejected"] == 2


def test_les_vraies_donnees_remplacent_la_demo(client, services, database):
    with database() as session:
        demo.seed(session)
        session.commit()
    services[8082] = (200, steps_export(user=demo.FATIMA))
    sync(client)
    with database() as session:
        rows = session.execute(select(AiRecord.demo, func.count()).where(
            AiRecord.user_id == demo.FATIMA, AiRecord.domain == "ACTIVITY").group_by(AiRecord.demo)).all()
        assert rows == [(False, 40)]
        demo.clear(session)
        session.commit()
        assert session.scalar(select(func.count(AiRecord.id))) == 40


def test_courbes_et_comparaison_au_profil(client, database):
    with database() as session:
        demo.seed(session)
        session.commit()
        analyse(session)
    curves = {c["metric"]: c for c in client.get(f"{API}/users/{demo.FATIMA}/history").json()}
    steps = curves["daily_steps"]
    assert len(steps["points"]) == 28 and steps["points"][-1]["date"] == str(config.today() - timedelta(days=1))
    assert steps["baseline"] > 0 and steps["baselineDisplay"].endswith("pas")
    if steps["forecast"]:
        assert steps["forecast"][1]["date"] == str(config.today() + timedelta(days=6))
    assert len(client.get(f"{API}/users/{demo.FATIMA}/history?days=7").json()[0]["points"]) == 7
    assert client.get(f"{API}/users/inconnu/history").json() == []

    profile = client.get(f"{API}/users/{demo.FATIMA}/cluster").json()
    assert profile["clusterId"] is not None and profile["peerCount"] >= 2
    metrics = {p["metric"] for p in profile["peers"]}
    assert "daily_steps" in metrics and "WEIGHT" not in metrics  # la sante n'est pas comparee


def test_codes_d_erreur(client):
    assert client.get(f"{API}/sync/99").status_code == 404
    assert client.get(f"{API}/users/inconnu/daily-report").status_code == 404
    assert client.get(f"{API}/users/inconnu/baseline").status_code == 404
    assert client.get(f"{API}/users/inconnu/recommendations").json() == []
    assert client.get(f"{API}/users/inconnu/cluster").json()["clusterId"] is None
    assert client.get(f"{API}/users/u1/trends?metric=nimporte").status_code == 400
    assert client.get(f"{API}/users/u1/daily-report?date=hier").status_code == 400
    assert client.get(f"{API}/users/u1/anomalies?from=2026-12-02&to=2026-12-01").status_code == 400


def test_documentation_et_sante_aux_memes_adresses_que_spring(client):
    paths = client.get("/v3/api-docs").json()["paths"]
    assert sum(len(methods) for methods in paths.values()) == 14  # 11 endpoints d'analyse + 3 de l'assistant
    assert client.get("/actuator/health").json() == {"status": "UP"}


def test_entrainement(client, database):
    with database() as session:
        demo.seed(session)
        session.commit()
    assert client.post(f"{API}/models/train").status_code == 202
    for _ in range(200):
        models = {m["name"]: m for m in client.get(f"{API}/models/metrics").json()}
        if models:
            break
        time.sleep(0.05)
    assert models["isolation-forest"]["metrics"]["trained"] and models["k-means"]["metrics"]["trained"]


def test_securite_keycloak(client, monkeypatch):
    key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    other = rsa.generate_private_key(public_exponent=65537, key_size=2048)

    class Keys:
        def get_signing_key_from_jwt(self, _):
            return type("Key", (), {"key": key.public_key()})

    monkeypatch.setattr(config.settings, "security_enabled", True)
    monkeypatch.setattr(security, "_keys", lambda: Keys())

    def get(path, sub, role, signer=key, expires=300, issuer=config.settings.issuer_uri, followed=None):
        claims = {"sub": sub, "iss": issuer, "realm_access": {"roles": [role]},
                  "exp": datetime.now(timezone.utc) + timedelta(seconds=expires)}
        if followed:
            claims["followed_user_id"] = followed
        token = jwt.encode(claims, signer, "RS256")
        return client.get(API + path, headers={"Authorization": f"Bearer {token}"}).status_code

    assert client.get(f"{API}/users/u1/cluster").status_code == 401
    assert get("/users/u1/cluster", "u1", "RETIREE") == 200
    assert get("/users/u2/cluster", "u1", "RETIREE") == 403
    assert get("/users/u2/cluster", "aidant", "CAREGIVER", followed="u2") == 200     # le senior qu'il suit
    assert get("/users/u3/cluster", "aidant", "CAREGIVER", followed="u2") == 403     # un autre senior
    assert get("/users/u2/cluster", "aidant", "CAREGIVER") == 403                    # aucun senior attribue
    assert get("/users/u3/cluster", "docteur", "SPECIALIST", followed="u2") == 403
    assert get("/users/u3/cluster", "admin", "ADMIN") == 200
    assert get("/users/u1/cluster", "u1", "RETIREE", signer=other) == 401
    assert get("/users/u1/cluster", "u1", "RETIREE", expires=-60) == 401
    assert get("/users/u1/cluster", "u1", "RETIREE", issuer="http://ailleurs") == 401
    assert get("/models/metrics", "u1", "RETIREE") == 403
    assert get("/models/metrics", "admin", "ADMIN") == 200


def test_evenement_sans_donnee_de_sante():
    report = module.analyse.__globals__["NewReport"](3, "u1", "2026-12-15", 2, False)
    assert set(events.report_event(report)) == {"eventId", "occurredAt", "userId", "reportId", "date", "pointsToWatch"}


def test_prochaine_collecte_a_deux_heures():
    assert main.next_run(datetime(2026, 12, 15, 1, 0)) == datetime(2026, 12, 15, 2, 0)
    assert main.next_run(datetime(2026, 12, 15, 2, 0)) == datetime(2026, 12, 16, 2, 0)


def test_aucun_port_devine_quand_eureka_est_actif(client, services, monkeypatch):
    """Un service absent d'Eureka n'est pas appele : un autre programme peut occuper son port."""
    monkeypatch.setattr(config.settings, "eureka_enabled", True)

    async def find(_, service):
        return "http://localhost:8082" if service == "MS2" else None

    monkeypatch.setattr(module.eureka, "find", find)
    services[8081] = (200, steps_export(user="intrus"))
    job = sync(client)
    assert job["sources"]["MS1"]["detail"] == "Absent d'Eureka" and job["recordsImported"] == 40
