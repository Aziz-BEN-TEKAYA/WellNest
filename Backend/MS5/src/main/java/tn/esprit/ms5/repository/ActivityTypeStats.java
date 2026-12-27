package tn.esprit.ms5.repository;

/** Hub : une ligne par type d'activite. */
public record ActivityTypeStats(Long activityTypeId, String activityType, String category, Double averageRating,
                                Long reviewCount, Long recommendedCount) {
}
