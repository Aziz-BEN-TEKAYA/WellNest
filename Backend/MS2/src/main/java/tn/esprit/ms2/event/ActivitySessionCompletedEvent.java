package tn.esprit.ms2.event;

import tn.esprit.ms2.entity.ActivitySession;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Evenement publie dans {@link KafkaTopics#ACTIVITY_SESSION_COMPLETED} (JSON).
 * Contient seulement ce dont les autres microservices ont besoin, jamais l'entite JPA.
 */
public record ActivitySessionCompletedEvent(
        String eventId,
        Instant occurredAt,
        String userId,
        Long sessionId,
        String activityType,
        String intensity,
        LocalDateTime startTime,
        int durationMinutes,
        double distanceMeters,
        int perceivedEffort
) {

    public static ActivitySessionCompletedEvent from(ActivitySession session) {
        var type = session.getActivityType();
        return new ActivitySessionCompletedEvent(
                UUID.randomUUID().toString(),
                Instant.now(),
                session.getUserId(),
                session.getId(),
                type == null ? null : type.getName(),
                type == null || type.getIntensity() == null ? null : type.getIntensity().name(),
                session.getStartTime(),
                session.getDurationMinutes(),
                session.getDistanceMeters(),
                session.getPerceivedEffort());
    }
}
