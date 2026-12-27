package tn.esprit.ms5.event;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Contrat A6, publie par MS2 : avis sur une seance d'activite physique. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SessionReviewedEvent(
        String eventId,
        Instant occurredAt,
        String userId,
        Long sessionId,
        Long activityTypeId,
        String activityType,
        String category,
        String intensity,
        Integer rating,
        String comment,
        Boolean recommended
) {
}
