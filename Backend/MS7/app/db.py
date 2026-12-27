"""Connexion a la base propre a MS7 (aucun acces aux bases des autres microservices).

En Docker : PostgreSQL, base ms7_db (meme serveur que MS4 a MS6, base separee). En local et dans les tests : SQLite.
"""
import logging
from pathlib import Path

from sqlalchemy import create_engine, text
from sqlalchemy.engine import make_url
from sqlalchemy.orm import DeclarativeBase, sessionmaker

from .config import settings


log = logging.getLogger(__name__)


class Base(DeclarativeBase):
    pass


def _engine(url: str):
    parsed = make_url(url)
    if parsed.get_backend_name() != "sqlite":
        return create_engine(url, pool_pre_ping=True)
    if parsed.database and parsed.database != ":memory:":
        Path(parsed.database).parent.mkdir(parents=True, exist_ok=True)
    return create_engine(url, connect_args={"check_same_thread": False, "timeout": 30})


engine = _engine(settings.database_url)
SessionLocal = sessionmaker(engine, expire_on_commit=False)


def get_session():
    with SessionLocal() as session:
        yield session


def ensure_database(url: str) -> None:
    """PostgreSQL : cree la base si elle n'existe pas encore.

    Le script infra/docker/postgres-init.sql ne s'execute qu'a la creation du volume : sur un volume plus ancien,
    ms7_db manque. On se connecte alors a la base d'administration « postgres » pour la creer.
    """
    parsed = make_url(url)
    if parsed.get_backend_name() != "postgresql" or not parsed.database:
        return
    admin = create_engine(parsed.set(database="postgres"), isolation_level="AUTOCOMMIT", pool_pre_ping=True)
    try:
        with admin.connect() as connection:
            exists = connection.execute(text("select 1 from pg_database where datname = :name"),
                                        {"name": parsed.database}).scalar()
            if not exists:
                # Nom issu de la configuration (pas d'une saisie) ; guillemets doubles echappes par securite
                connection.execute(text('create database "%s"' % parsed.database.replace('"', '""')))
                log.info("Base PostgreSQL %s creee", parsed.database)
    finally:
        admin.dispose()


def create_tables() -> None:
    from . import models  # noqa: F401  (enregistre les tables)
    ensure_database(settings.database_url)
    Base.metadata.create_all(engine)
