package tn.esprit.ms5.mapper;

import org.springframework.stereotype.Component;

import tn.esprit.ms5.dto.review.ReviewResponse;
import tn.esprit.ms5.entity.Activity;
import tn.esprit.ms5.entity.Participation;
import tn.esprit.ms5.entity.Review;

/** Conversion manuelle Review -> DTO. Aucun identifiant d'auteur n'est expose. */
@Component
public class ReviewMapper {

    public ReviewResponse toResponse(Review review, String currentUserId) {
        Participation participation = review.getParticipation();
        Activity activity = participation.getActivity();
        return new ReviewResponse(
                review.getId(),
                activity.getId(),
                activity.getTitle(),
                review.getAuthorName(),
                currentUserId != null && currentUserId.equals(participation.getParticipantUserId()),
                review.getRating(),
                review.getComment(),
                review.getCreatedAt(),
                review.getUpdatedAt()
        );
    }
}