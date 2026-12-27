package tn.esprit.ms5.repository;

/** Hub : ce que le cercle du senior a aime, par type d'activite. */
public record CircleActivityStats(Long activityTypeId, String activityType, Long relativesCount,
                                  Double averageRating) {
}
