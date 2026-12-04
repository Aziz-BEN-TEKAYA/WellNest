package tn.esprit.ms5.dto.activity;

import java.time.Instant;
import java.time.LocalDateTime;

import tn.esprit.ms5.entity.enums.ActivityCategory;
import tn.esprit.ms5.entity.enums.ActivityStatus;
import tn.esprit.ms5.entity.enums.ActivityType;
import tn.esprit.ms5.entity.enums.ActivityVisibility;
import tn.esprit.ms5.entity.enums.UserRole;

/**
 * Representation publique d'une activite (aucune entite JPA).
 * Les trois compteurs valent 0 pour l'instant : T4 les calculera (participations et avis).
 * "version" est a renvoyer telle quelle dans la requete de modification.
 */
public record ActivityResponse(
        Long id,
        String title,
        String description,
        ActivityCategory category,
        ActivityType type,
        ActivityVisibility visibility,
        String location,
        String city,
        LocalDateTime startDateTime,
        LocalDateTime endDateTime,
        Integer maxCapacity,
        ActivityStatus status,
        String organizerId,
        String organizerName,
        UserRole organizerRole,
        int acceptedParticipationCount,
        int pendingRequestCount,
        int reviewCount,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}