"""
Lecture en direct des donnees du retraite dans les autres microservices (adresse trouvee dans Eureka).

Le jeton du retraite est transmis tel quel : chaque microservice applique ses propres regles d'acces
(MS5 exige toujours un jeton valide). Un service arrete ne bloque pas l'assistant : la reponse le dit simplement.
"""
from urllib.parse import quote

import httpx

from .. import eureka
from ..config import settings

PORTS = {"MS2": 8082, "MS3": 8083, "MS5": 8085}  # seulement sans Eureka (tests, poste isole)
TIMEOUT = 4


class Unavailable(Exception):
    """Le microservice n'a pas repondu correctement."""


async def get_json(service: str, path: str, token: str | None):
    async with httpx.AsyncClient(timeout=TIMEOUT) as client:
        base = (await eureka.find(client, service) if settings.eureka_enabled
                else f"http://localhost:{PORTS[service]}")
        if base is None:
            raise Unavailable(service)
        headers = {"Authorization": f"Bearer {token}"} if token else {}
        try:
            response = await client.get(base + path, headers=headers)
        except httpx.HTTPError as error:
            raise Unavailable(service) from error
    if response.status_code == 404:
        return None
    if response.status_code != 200:
        raise Unavailable(service)
    try:
        return response.json()
    except ValueError as error:
        raise Unavailable(service) from error


async def daily_activities(user_id: str, token: str | None):
    return await get_json("MS2", f"/api/v1/activity/recommendations/daily?userId={quote(user_id)}", token)


async def health_profile(user_id: str, token: str | None):
    return await get_json("MS3", f"/api/health/profiles/user/{quote(user_id)}", token)


async def upcoming_outings(token: str | None):
    return await get_json("MS5", "/api/activities/upcoming", token)


async def my_participations(token: str | None):
    return await get_json("MS5", "/api/participations/mine", token)
