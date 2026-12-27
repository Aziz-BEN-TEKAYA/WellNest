package tn.esprit.ms5.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Contrat A1, publie par MS3. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MeasurementToWatchEvent(
        String eventId,
        String userId,
        String name,
        Double value,
        String unit
) {
}
