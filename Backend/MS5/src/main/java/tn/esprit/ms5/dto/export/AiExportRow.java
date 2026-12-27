package tn.esprit.ms5.dto.export;

import java.time.LocalDateTime;

/** Format d'echange commun lu par MS7 (collector.py) : le champ obligatoire est "timestamp". */
public record AiExportRow(String userId, LocalDateTime timestamp, String metric, double value, String unit) {
}
