"""Reglages de MS7, lus dans les variables d'environnement (memes noms que les autres microservices)."""
import os
from dataclasses import dataclass, field
from datetime import date, datetime
from pathlib import Path
from zoneinfo import ZoneInfo

BASE_DIR = Path(__file__).resolve().parent.parent
ZONE = ZoneInfo("Africa/Tunis")


def _flag(name: str, default: bool) -> bool:
    return os.getenv(name, str(default)).strip().lower() == "true"


@dataclass
class Settings:
    host: str = field(default_factory=lambda: os.getenv("MS7_HOST", "127.0.0.1"))
    # Lien affiche dans la page Eureka (vide : http://host:port/actuator/info)
    status_page_url: str = field(default_factory=lambda: os.getenv("MS7_STATUS_PAGE_URL", ""))
    port: int = field(default_factory=lambda: int(os.getenv("MS7_PORT", "8087")))
    # SQLite par defaut (rien a installer). PostgreSQL : postgresql+psycopg://user:motdepasse@localhost:5432/ms7_db
    database_url: str = field(default_factory=lambda: os.getenv(
        "MS7_DATABASE_URL", f"sqlite:///{(BASE_DIR / 'data' / 'ms7.db').as_posix()}"))

    eureka_enabled: bool = field(default_factory=lambda: _flag("WELLNEST_EUREKA_ENABLED", True))
    eureka_url: str = field(default_factory=lambda: os.getenv("EUREKA_URL", "http://localhost:8761/eureka"))

    kafka_enabled: bool = field(default_factory=lambda: _flag("WELLNEST_KAFKA_ENABLED", True))
    kafka_servers: str = field(default_factory=lambda: os.getenv("KAFKA_BOOTSTRAP_SERVERS", "localhost:9092"))

    security_enabled: bool = field(default_factory=lambda: _flag("WELLNEST_SECURITY_ENABLED", False))
    issuer_uri: str = field(default_factory=lambda: os.getenv(
        "KEYCLOAK_ISSUER_URI", "http://localhost:8180/realms/wellnest"))
    # Adresse pour joindre Keycloak (cles publiques, jeton du compte technique). Sous Docker : http://keycloak:8180/...,
    # alors que les jetons gardent l'emetteur public (localhost:8180), comme jwk-set-uri cote Spring.
    keycloak_realm_uri: str = field(default_factory=lambda: os.getenv(
        "KEYCLOAK_REALM_URI", os.getenv("KEYCLOAK_ISSUER_URI", "http://localhost:8180/realms/wellnest")))
    # Compte technique de MS7 (client Keycloak "ai-engine", role AI_ENGINE) pour lire les exports
    client_id: str = field(default_factory=lambda: os.getenv("MS7_CLIENT_ID", "ai-engine"))
    client_secret: str = field(default_factory=lambda: os.getenv("MS7_CLIENT_SECRET", "wellnest-ai-engine-dev-secret"))

    scheduling_enabled: bool = field(default_factory=lambda: _flag("WELLNEST_SCHEDULING_ENABLED", True))
    sync_hour: int = field(default_factory=lambda: int(os.getenv("MS7_SYNC_HOUR", "2")))

    # IA locale (Ollama) : facultative. Sans elle, le resume est redige avec des phrases modeles.
    llm_enabled: bool = field(default_factory=lambda: _flag("MS7_LLM_ENABLED", True))
    llm_url: str = field(default_factory=lambda: os.getenv("MS7_LLM_URL", "http://localhost:11434"))
    llm_model: str = field(default_factory=lambda: os.getenv("MS7_LLM_MODEL", "qwen2.5:3b"))


settings = Settings()


def now() -> datetime:
    """Heure de Tunis, sans fuseau (comme les LocalDateTime des autres microservices)."""
    return datetime.now(ZONE).replace(tzinfo=None, microsecond=0)


def today() -> date:
    return now().date()
