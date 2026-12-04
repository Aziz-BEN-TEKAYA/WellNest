package tn.esprit.ms5.dto.visit;

import java.time.Instant;
import java.time.LocalDateTime;

import tn.esprit.ms5.entity.enums.VisitStatus;

/** Representation publique d'une visite : aucune entite JPA, aucun identifiant de proprietaire. */
public record VisitResponse(
        Long id,
        Long contactId,
        String contactName,
        String title,
        LocalDateTime scheduledStart,
        LocalDateTime scheduledEnd,
        String location,
        VisitStatus status,
        String notes,
        Instant createdAt,
        Instant updatedAt
) {
}