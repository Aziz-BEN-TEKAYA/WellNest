package tn.esprit.ms2.event;

import tn.esprit.ms2.entity.MobilityAlert;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Evenement publie dans {@link KafkaTopics#MOBILITY_ALERT_RAISED} (JSON).
 * deviationPercent negatif = baisse par rapport a la reference du senior.
 */
public record MobilityAlertRaisedEvent(
        String eventId,
        Instant occurredAt,
        String userId,
        Long alertId,
        String alertType,
        LocalDate detectedOn,
        double baselineValue,
        double observedValue,
        double deviationPercent
) {

    public static MobilityAlertRaisedEvent from(MobilityAlert alert) {
        return new MobilityAlertRaisedEvent(
                UUID.randomUUID().toString(),
                Instant.now(),
                alert.getUserId(),
                alert.getId(),
                alert.getAlertType().name(),
                alert.getDetectedOn(),
                alert.getBaselineValue(),
                alert.getObservedValue(),
                alert.getDeviationPercent());
    }
}
