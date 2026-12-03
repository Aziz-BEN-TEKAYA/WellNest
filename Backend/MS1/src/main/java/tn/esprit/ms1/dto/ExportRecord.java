package tn.esprit.ms1.dto;

import java.time.LocalDateTime;

/** Format d'echange commun avec MS7 (AI Engine) : voir Backend/MS7/README.md. */
public record ExportRecord(
        String userId,
        LocalDateTime timestamp,
        String metric,
        Double value,
        String unit,
        String source,
        String quality) {
}
