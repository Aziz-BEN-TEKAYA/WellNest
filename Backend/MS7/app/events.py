"""
Kafka. Consomme les signaux des autres microservices (-> nouvelle analyse) et publie
wellnest.ai.daily-report-ready (MS5 previent un proche si le senior a donne son consentement).
Kafka arrete : MS7 continue de fonctionner et reessaie en arriere-plan.
"""
import asyncio
import json
import logging
import uuid
from datetime import datetime, timezone

from aiokafka import AIOKafkaConsumer, AIOKafkaProducer
from aiokafka.errors import KafkaError

from .config import settings

log = logging.getLogger("ms7.events")

REPORT_READY = "wellnest.ai.daily-report-ready"
SIGNALS = ["wellnest.activity.mobility-alert-raised", "wellnest.sleep.poor-night-detected",
           "wellnest.health.measurement-to-watch"]
GROUP = "ai-engine"
RETRY_SECONDS = 30


async def consume(on_event) -> None:
    """on_event(topic) rend la main tout de suite : la lecture n'est jamais bloquee."""
    warned = False
    while True:
        # latest : l'analyse relit toutes les donnees, les anciens signaux n'apportent rien
        consumer = AIOKafkaConsumer(*SIGNALS, bootstrap_servers=settings.kafka_servers, group_id=GROUP,
                                    auto_offset_reset="latest")
        try:
            await consumer.start()
            log.info("Kafka : écoute de %s", ", ".join(SIGNALS))
            warned = False
            async for message in consumer:
                on_event(message.topic)
        except (KafkaError, OSError) as error:
            if not warned:
                log.warning("Kafka injoignable, nouvel essai toutes les %d s : %r", RETRY_SECONDS, error)
            warned = True
        finally:
            await consumer.stop()
        await asyncio.sleep(RETRY_SECONDS)


def report_event(report) -> dict:
    """Aucune donnee de sante dans l'evenement : seulement « le rapport est pret »."""
    return {"eventId": str(uuid.uuid4()), "occurredAt": datetime.now(timezone.utc).isoformat(),
            "userId": report.user_id, "reportId": report.report_id, "date": report.date,
            "pointsToWatch": report.to_watch}


async def publish_reports(reports) -> None:
    real = [r for r in reports if not r.simulated]  # jamais de notification pour des donnees simulees
    if not settings.kafka_enabled or not real:
        return
    producer = AIOKafkaProducer(bootstrap_servers=settings.kafka_servers, acks="all", request_timeout_ms=5000)
    try:
        await producer.start()
        for report in real:
            await producer.send_and_wait(REPORT_READY, json.dumps(report_event(report)).encode(),
                                         key=report.user_id.encode())
        log.info("%d événement(s) publié(s) dans %s", len(real), REPORT_READY)
    except (KafkaError, OSError) as error:
        log.warning("Événements NON publiés dans %s : %r", REPORT_READY, error)
    finally:
        await producer.stop()
