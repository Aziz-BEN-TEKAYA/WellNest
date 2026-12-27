package tn.esprit.ms5.event;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Contrat A3, tel que MS2 le lit (MS4 ne le publie pas encore). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PoorNightDetectedEvent(
        String eventId,
        String userId,
        Long sleepRecordId,
        LocalDate sleepDate
) {
}
