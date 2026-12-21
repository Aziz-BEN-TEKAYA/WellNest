import os

# Avant tout import de app : base temporaire, aucun service externe
os.environ.update(WELLNEST_EUREKA_ENABLED="false", WELLNEST_KAFKA_ENABLED="false",
                  WELLNEST_SCHEDULING_ENABLED="false", WELLNEST_SECURITY_ENABLED="false", MS7_LLM_ENABLED="false")

import pytest
from fastapi.testclient import TestClient
from sqlalchemy import create_engine

from app import collector as collector_module
from app import db, main


@pytest.fixture
def database(monkeypatch, tmp_path):
    engine = create_engine(f"sqlite:///{tmp_path}/ms7.db", connect_args={"timeout": 30})
    db.SessionLocal.configure(bind=engine)
    monkeypatch.setattr(db, "engine", engine)
    monkeypatch.setattr(main, "engine", engine)
    db.create_tables()
    yield db.SessionLocal
    engine.dispose()


@pytest.fixture
def client(database, monkeypatch):
    monkeypatch.setattr(main, "collector", collector_module.Collector())
    with TestClient(main.app) as test_client:
        yield test_client
