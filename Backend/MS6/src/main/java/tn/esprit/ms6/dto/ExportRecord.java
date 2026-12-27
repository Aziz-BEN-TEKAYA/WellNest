package tn.esprit.ms6.dto;

import java.time.LocalDateTime;

/** Format d'échange commun avec l'AI Engine (mêmes champs que MS1, MS2 et MS3). */
public record ExportRecord(String userId, LocalDateTime timestamp, String metric, Double value,
                           String unit, String source, String quality) {
}