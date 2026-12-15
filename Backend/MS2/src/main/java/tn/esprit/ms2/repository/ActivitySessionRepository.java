package tn.esprit.ms2.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.esprit.ms2.entity.ActivitySession;

import java.time.LocalDateTime;
import java.util.List;

public interface ActivitySessionRepository extends JpaRepository<ActivitySession, Long> {

    boolean existsByActivityTypeId(Long activityTypeId);

    List<ActivitySession> findByUserIdOrderByStartTimeDesc(String userId);

    List<ActivitySession> findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(String userId,
                                                                             LocalDateTime from,
                                                                             LocalDateTime to);

    List<ActivitySession> findByActivityTypeCategoryId(Long categoryId);

    /** Seances saisies avec une duree mais sans heure de fin (completees par une tache planifiee). */
    List<ActivitySession> findByEndTimeIsNullAndDurationMinutesGreaterThan(int minutes);

    /** Note moyenne et nombre d'avis des seniors, par type d'activite (seances notees uniquement). */
    @Query("""
            select s.activityType.id as activityTypeId, avg(s.feedbackRating) as averageRating,
                   count(s.feedbackRating) as reviewCount
            from ActivitySession s
            where s.feedbackRating is not null
            group by s.activityType.id
            """)
    List<ActivityRating> ratingsByActivityType();

    interface ActivityRating {
        Long getActivityTypeId();

        Double getAverageRating();

        Long getReviewCount();
    }
}
