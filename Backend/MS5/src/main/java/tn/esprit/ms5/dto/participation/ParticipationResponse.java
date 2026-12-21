package tn.esprit.ms5.dto.participation;

import java.time.Instant;
import java.time.LocalDateTime;

import tn.esprit.ms5.entity.enums.ActivityStatus;
import tn.esprit.ms5.entity.enums.ParticipationOrigin;
import tn.esprit.ms5.entity.enums.ParticipationStatus;
import tn.esprit.ms5.entity.enums.UserRole;

/**
 * Representation d'une participation, avec un resume de l'activite (un invite d'une activite INVITATION_ONLY
 * ne peut pas ouvrir la fiche T3 : il voit ici l'essentiel). participantRole vide = proche sans compte.
 */
public record ParticipationResponse(
        Long id,
        Long activityId,
        String activityTitle,
        LocalDateTime activityStart,
        LocalDateTime activityEnd,
        String activityLocation,
        String activityCity,
        ActivityStatus activityStatus,
        String organizerName,
        Long contactId,
        String participantName,
        UserRole participantRole,
        ParticipationOrigin origin,
        ParticipationStatus status,
        String message,
        Instant requestedAt,
        Instant respondedAt
) {
}