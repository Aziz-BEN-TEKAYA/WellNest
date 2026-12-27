package tn.esprit.ms5.dto.hub;

import java.time.LocalDateTime;
import java.util.List;

/** Reponse du hub. Aucun userId ni nom d'auteur n'est expose. */
public record ActivityHubResponse(
        List<PhysicalActivity> physicalActivities,
        List<SocialActivity> socialActivities,
        List<LovedActivity> lovedByMyCircle,
        List<String> suggestions
) {

    public record PhysicalActivity(Long activityTypeId, String activityType, String category, double averageRating,
                                   long reviewCount, long recommendedCount, List<String> lastComments) {
    }

    public record SocialActivity(Long id, String title, LocalDateTime startDateTime, Double averageRating,
                                 long reviewCount) {
    }

    public record LovedActivity(String activityType, long relativesCount, double averageRating) {
    }
}
