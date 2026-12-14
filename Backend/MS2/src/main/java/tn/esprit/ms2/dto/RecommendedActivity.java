package tn.esprit.ms2.dto;

import tn.esprit.ms2.entity.enums.IntensityLevel;

/**
 * Activite proposee dans les recommandations du jour.
 *
 * @param averageRating note moyenne donnee par les seniors (1 a 5, arrondie a 0,1), null si aucun avis
 * @param reviewCount   nombre d'avis
 */
public record RecommendedActivity(
        Long id,
        String name,
        IntensityLevel intensity,
        Long categoryId,
        String categoryName,
        Double averageRating,
        long reviewCount
) {
}
