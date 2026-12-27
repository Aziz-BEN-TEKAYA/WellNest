package tn.esprit.ms5.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Contrat publie par MS7 (aucune donnee de sante detaillee). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DailyReportReadyEvent(
        String eventId,
        String userId,
        Integer pointsToWatch
) {
}
