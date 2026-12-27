package tn.esprit.ms5.event;

import java.time.Instant;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Contrat A2, copie des champs publies par MS2 (MobilityAlertRaisedEvent). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MobilityAlertRaisedEvent(
        String eventId,
        Instant occurredAt,
        String userId,
        Long alertId,
        String alertType,
        LocalDate detectedOn,
        Double baselineValue,
        Double observedValue,
        Double deviationPercent
) {
}
