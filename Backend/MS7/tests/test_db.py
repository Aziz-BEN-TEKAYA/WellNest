"""Choix de la base : PostgreSQL en Docker (base creee si elle manque), SQLite ailleurs."""
from app import db


def test_ensure_database_ne_fait_rien_pour_sqlite(tmp_path, monkeypatch):
    appels = []
    monkeypatch.setattr(db, "create_engine", lambda *a, **k: appels.append(a))
    db.ensure_database(f"sqlite:///{tmp_path}/ms7.db")
    assert appels == []


def test_ensure_database_cree_la_base_manquante_depuis_la_base_d_administration(monkeypatch):
    vus = {"sql": []}

    class Resultat:
        def scalar(self):
            return None  # la base n'existe pas encore

    class FausseConnexion:
        def __enter__(self):
            return self

        def __exit__(self, *exc):
            return False

        def execute(self, statement, params=None):
            vus["sql"].append(str(statement))
            return Resultat()

    class FauxMoteur:
        def connect(self):
            return FausseConnexion()

        def dispose(self):
            vus["dispose"] = True

    def faux_create_engine(url, **kwargs):
        vus["url"] = url
        vus["isolation"] = kwargs.get("isolation_level")
        return FauxMoteur()

    monkeypatch.setattr(db, "create_engine", faux_create_engine)
    db.ensure_database("postgresql+psycopg://postgres:secret@postgres:5432/ms7_db")

    assert vus["url"].database == "postgres"
    assert vus["isolation"] == "AUTOCOMMIT"
    assert vus["sql"][-1] == 'create database "ms7_db"'
    assert vus["dispose"]
