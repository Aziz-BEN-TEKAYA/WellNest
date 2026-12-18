package tn.esprit.ms2.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Bilan des seances d'un utilisateur pour une categorie d'activite")
public record CategoryActivityStats(
        Long categoryId,
        String categoryName,
        Long sessionCount,
        Long totalMinutes,
        Double totalDistanceMeters,
        @Schema(description = "Effort ressenti moyen (1 a 10), null si aucun effort n'a ete note")
        Double averageEffort
) {
}
