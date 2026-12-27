package tn.esprit.ms4.dto;

import java.time.LocalDateTime;

/** Format d'echange commun avec l'AI Engine : voir Backend/MS7/README.md (memes champs que MS1, MS2 et MS3). */
public record ExportRecord(String userId, LocalDateTime timestamp, String metric, Double value,
                           String unit, String source, String quality) {
}
