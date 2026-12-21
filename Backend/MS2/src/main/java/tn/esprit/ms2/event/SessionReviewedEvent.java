package tn.esprit.ms2.event;

import tn.esprit.ms2.entity.ActivitySession;

import java.time.Instant;
import java.util.UUID;

/**
 * Evenement publie dans {@link KafkaTopics#ACTIVITY_SESSION_REVIEWED} (JSON) quand un senior
 * donne (ou modifie) son avis sur une seance. Le consommateur garde le dernier avis par sessionId.
 */
public record SessionReviewedEvent(
        String eventId,
        Instant occurredAt,
        String userId,
        Long sessionId,
        Long activityTypeId,
        String activityType,
        String category,
        String intensity,
        int rating,
        String comment,
        Boolean recommended
) {

    public static SessionReviewedEvent from(ActivitySession session) {
        var type = session.getActivityType();
        return new SessionReviewedEvent(
                UUID.randomUUID().toString(),
                Instant.now(),
                session.getUserId(),
                session.getId(),
                type.getId(),
                type.getName(),
                type.getCategory() == null ? null : type.getCategory().getName(),
                type.getIntensity() == null ? null : type.getIntensity().name(),
                session.getFeedbackRating(),
                session.getFeedbackComment(),
                session.getFeedbackRecommended());
    }
}
