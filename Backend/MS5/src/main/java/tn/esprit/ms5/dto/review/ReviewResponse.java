package tn.esprit.ms5.dto.review;

import java.time.Instant;

/** "mine" : vrai si l'avis est celui de l'utilisateur connecte (pour afficher modifier/supprimer). */
public record ReviewResponse(
        Long id,
        Long activityId,
        String activityTitle,
        String authorName,
        boolean mine,
        Integer rating,
        String comment,
        Instant createdAt,
        Instant updatedAt
) {
}