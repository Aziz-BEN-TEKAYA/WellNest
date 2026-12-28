"""Petit client Eureka : MS7 s'enregistre comme les services Spring et trouve les autres par leur nom."""
import asyncio
import logging
import random

import httpx

from .config import settings

log = logging.getLogger("ms7.eureka")
APP = "MS7"
HEARTBEAT_SECONDS = 10


def _instance() -> dict:
    base = f"http://{settings.host}:{settings.port}"
    return {"instance": {
        "instanceId": f"{settings.host}:{APP}:{settings.port}",
        "app": APP, "vipAddress": APP, "secureVipAddress": APP,
        "hostName": settings.host, "ipAddr": settings.host, "status": "UP",
        "port": {"$": settings.port, "@enabled": "true"}, "securePort": {"$": 443, "@enabled": "false"},
        "homePageUrl": f"{base}/", "statusPageUrl": settings.status_page_url or f"{base}/actuator/info",
        "healthCheckUrl": f"{base}/actuator/health",
        "dataCenterInfo": {"@class": "com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo", "name": "MyOwn"},
        "leaseInfo": {"renewalIntervalInSecs": HEARTBEAT_SECONDS, "durationInSecs": 3 * HEARTBEAT_SECONDS},
    }}


async def keep_registered() -> None:
    """Enregistrement puis battement de coeur ; Eureka peut demarrer apres MS7 ou redemarrer."""
    url = f"{settings.eureka_url}/apps/{APP}"
    instance_id = _instance()["instance"]["instanceId"]
    connected = None
    async with httpx.AsyncClient(timeout=3) as client:
        try:
            while True:
                try:
                    beat = await client.put(f"{url}/{instance_id}")
                    if beat.status_code == 404:
                        (await client.post(url, json=_instance())).raise_for_status()
                    else:
                        beat.raise_for_status()
                    if connected is not True:
                        log.info("Enregistré dans Eureka (%s)", instance_id)
                    connected = True
                except httpx.HTTPError as error:
                    if connected is not False:
                        log.warning("Eureka injoignable, nouvel essai toutes les %d s : %r", HEARTBEAT_SECONDS, error)
                    connected = False
                await asyncio.sleep(HEARTBEAT_SECONDS)
        finally:
            if connected:
                try:
                    await client.delete(f"{url}/{instance_id}")
                except httpx.HTTPError:
                    pass


async def find(client: httpx.AsyncClient, service: str) -> str | None:
    """URL d'une instance UP du service, ou None (Eureka arrete ou service absent)."""
    try:
        response = await client.get(f"{settings.eureka_url}/apps/{service}", headers={"Accept": "application/json"})
        if response.status_code != 200:
            return None
        instances = response.json()["application"]["instance"]
        instances = instances if isinstance(instances, list) else [instances]
        up = [i for i in instances if i.get("status") == "UP"]
        if not up:
            return None
        chosen = random.choice(up)
        return f"http://{chosen['ipAddr']}:{chosen['port']['$']}"
    except (httpx.HTTPError, KeyError, ValueError):
        return None
