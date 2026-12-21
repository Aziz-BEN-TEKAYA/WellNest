package tn.esprit.ms2.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;

/**
 * Evenement recu de Sleep & Wellness (MS4) dans {@link KafkaTopics#SLEEP_POOR_NIGHT_DETECTED}.
 * Seuls les champs utiles a Physical Activity sont lus ; les autres sont ignores.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PoorNightDetectedEvent(
        String eventId,
        String userId,
        Long sleepRecordId,
        LocalDate sleepDate,
        Integer sleepQuality,
        Integer nightWakings,
        Integer durationMinutes
) {
}
