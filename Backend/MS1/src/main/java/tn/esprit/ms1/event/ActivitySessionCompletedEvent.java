package tn.esprit.ms1.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Evenement publie par MS2 : wellnest.activity.session-completed.
 * Seuls les champs utiles a MS1 sont lus, les autres sont ignores.
 * intensity : LOW, MODERATE ou HIGH.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ActivitySessionCompletedEvent(
        String eventId,
        String userId,
        Long sessionId,
        String activityType,
        String intensity,
        Integer durationMinutes
) {
}
