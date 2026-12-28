"""
Securite Keycloak, memes regles que les autres microservices.
WELLNEST_SECURITY_ENABLED=false (defaut) : tout est ouvert, comme MS2 et la Gateway.
"""
from dataclasses import dataclass, field
from functools import lru_cache

import jwt
from fastapi import Depends, HTTPException
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from .config import settings

SUPPORT_ROLES = {"CAREGIVER", "SPECIALIST"}   # seulement pour le senior suivi
FOLLOWED_CLAIM = "followed_user_id"
bearer = HTTPBearer(auto_error=False, description="Token Keycloak (realm wellnest)")


@dataclass
class User:
    id: str | None = None
    roles: set[str] = field(default_factory=set)
    followed: str | None = None               # senior suivi par un aidant ou un specialiste


@lru_cache
def _keys() -> jwt.PyJWKClient:
    return jwt.PyJWKClient(f"{settings.keycloak_realm_uri}/protocol/openid-connect/certs", timeout=5)


def decode(token: str) -> dict:
    """Signature (cle publique de Keycloak), expiration et emetteur."""
    key = _keys().get_signing_key_from_jwt(token).key
    return jwt.decode(token, key, algorithms=["RS256"], issuer=settings.issuer_uri,
                      options={"verify_aud": False, "require": ["exp", "iss", "sub"]})


def current_user(credentials: HTTPAuthorizationCredentials | None = Depends(bearer)) -> User | None:
    """None = securite desactivee."""
    if not settings.security_enabled:
        return None
    if credentials is None:
        raise HTTPException(401, "Token absent", {"WWW-Authenticate": "Bearer"})
    try:
        claims = decode(credentials.credentials)
    except jwt.PyJWKClientConnectionError:
        raise HTTPException(503, "Keycloak injoignable") from None
    except jwt.PyJWTError:
        raise HTTPException(401, "Token invalide ou expiré", {"WWW-Authenticate": "Bearer"}) from None
    return User(claims["sub"], set(claims.get("realm_access", {}).get("roles", [])), claims.get(FOLLOWED_CLAIM))


def require_access(user_id: str, user: User | None = Depends(current_user)) -> str:
    """Un senior ne lit que SES analyses ; aidant et specialiste celles du senior suivi ; admin : tout senior."""
    allowed = (user is None or user.id == user_id or "ADMIN" in user.roles
               or (user.followed == user_id and bool(user.roles & SUPPORT_ROLES)))
    if not allowed:
        raise HTTPException(403, "Vous ne pouvez accéder qu'à vos propres données")
    return user_id


def require_admin(user: User | None = Depends(current_user)) -> None:
    if user and "ADMIN" not in user.roles:
        raise HTTPException(403, "Réservé à l'administrateur")
