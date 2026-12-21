package tn.esprit.ms5.dto.analysis;

import java.time.Instant;
import java.time.LocalDate;

import tn.esprit.ms5.entity.enums.DataQuality;
import tn.esprit.ms5.entity.enums.ParticipationTrend;

/** Analyse de la participation sociale enregistree. variationPercent est null si la comparaison est impossible. */
public record ParticipationAnalysisResponse(
        Long id,
        LocalDate periodStart,
        LocalDate periodEnd,
        Integer windowDays,
        Integer interactionCount,
        Integer visitCount,
        Integer activityCount,
        Double baselineAverage,
        Double variationPercent,
        ParticipationTrend trend,
        DataQuality quality,
        Instant computedAt,
        String note
) {
}