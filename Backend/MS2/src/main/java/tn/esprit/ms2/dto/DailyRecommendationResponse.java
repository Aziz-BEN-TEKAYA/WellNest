package tn.esprit.ms2.dto;

import tn.esprit.ms2.entity.enums.IntensityLevel;

import java.time.LocalDate;
import java.util.List;

/**
 * Activites recommandees pour un senior a une date donnee.
 *
 * @param maxIntensity  intensite maximale retenue apres toutes les regles
 * @param healthStatus  reponse de Health Profile (STABLE, TO_WATCH) ou du fallback (NO_PROFILE, UNAVAILABLE)
 * @param reasons       explication de chaque limite appliquee (affichable tel quel au senior ou a l'aidant)
 * @param activities    types d'activite adaptes aux seniors, sous l'intensite maximale, hors categories exclues,
 *                      les mieux notes par les seniors en premier
 */
public record DailyRecommendationResponse(
        String userId,
        LocalDate date,
        IntensityLevel maxIntensity,
        String healthStatus,
        List<String> reasons,
        List<RecommendedActivity> activities
) {
}
