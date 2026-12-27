"""Point d'entree de MS7, WellNest AI Engine. Demarrage : python -m app.main"""
import asyncio
import logging
from contextlib import asynccontextmanager, suppress
from datetime import datetime, timedelta

import uvicorn
from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from sqlalchemy import text

from . import config, eureka, events
from .collector import close_interrupted_jobs, collector, last_success
from .config import settings
from .db import create_tables, engine
from .assistant.api import router as assistant_router
from .assistant.model import model as assistant_model
from .routes import router

log = logging.getLogger("ms7")


def next_run(current: datetime) -> datetime:
    """Prochaine collecte de nuit (2 h par defaut, heure de Tunis)."""
    target = current.replace(hour=settings.sync_hour, minute=0, second=0, microsecond=0)
    return target if target > current else target + timedelta(days=1)


async def nightly() -> None:
    # PC eteint cette nuit : rattrapage au demarrage (30 s pour laisser les autres services demarrer)
    last = last_success()
    if last is None or last.date() < config.today():
        await asyncio.sleep(30)
        await collector.start("STARTUP")
    while True:
        target = next_run(config.now())
        while config.now() < target:  # par petites attentes : le PC peut etre mis en veille
            await asyncio.sleep(60)
        await collector.start("NIGHTLY")


@asynccontextmanager
async def lifespan(_: FastAPI):
    create_tables()
    close_interrupted_jobs()
    await asyncio.to_thread(assistant_model)  # entraine le modele de l'assistant (< 1 s)
    background = []
    if settings.eureka_enabled:
        background.append(asyncio.create_task(eureka.keep_registered()))
    if settings.kafka_enabled:
        background.append(asyncio.create_task(
            events.consume(lambda topic: collector.spawn(collector.on_event(topic)))))
    if settings.scheduling_enabled:
        background.append(asyncio.create_task(nightly()))
    yield
    for task in [*background, *collector.tasks]:
        task.cancel()
        with suppress(asyncio.CancelledError, Exception):
            await task


app = FastAPI(
    title="WellNest AI Engine (MS7)", version="1.0.0", lifespan=lifespan,
    description="Analyse des habitudes, anomalies, profils, tendances, rapport du jour et assistant du retraité. "
                "Aucun diagnostic médical.",
    openapi_url="/v3/api-docs", docs_url="/swagger-ui.html")  # memes adresses que les services Spring
app.include_router(router)
app.include_router(assistant_router)


@app.exception_handler(RequestValidationError)
async def invalid_request(_: Request, error: RequestValidationError):
    fields = ", ".join(str(e["loc"][-1]) for e in error.errors())
    return JSONResponse({"detail": f"Paramètre invalide : {fields}"}, status_code=400)


@app.get("/actuator/health", include_in_schema=False)
def health():
    try:
        with engine.connect() as connection:
            connection.execute(text("select 1"))
        return {"status": "UP"}
    except Exception:
        log.exception("Base de données injoignable")
        return JSONResponse({"status": "DOWN"}, status_code=503)


@app.get("/actuator/info", include_in_schema=False)
def info():
    return {"app": {"name": "WellNest - AI Engine", "base-url": "/api/v1/ai", "owner": "Collectif"}}


if __name__ == "__main__":
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s : %(message)s")
    logging.getLogger("httpx").setLevel(logging.WARNING)
    logging.getLogger("aiokafka").setLevel(logging.ERROR)
    logging.getLogger("aiokafka.cluster").setLevel(logging.CRITICAL)  # topic pas encore cree : normal
    uvicorn.run(app, host=settings.host, port=settings.port)
