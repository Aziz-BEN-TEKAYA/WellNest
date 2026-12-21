package tn.esprit.ms2.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.ms2.dto.CategoryActivityStats;
import tn.esprit.ms2.entity.ActivitySession;

import java.time.LocalDateTime;
import java.util.List;

public interface ActivitySessionRepository extends JpaRepository<ActivitySession, Long> {

    boolean existsByActivityTypeId(Long activityTypeId);

    List<ActivitySession> findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(String userId,
                                                                             LocalDateTime from,
                                                                             LocalDateTime to);

    /** Mots-cles qui traversent deux associations : seance -> type d'activite -> categorie. */
    List<ActivitySession> findByUserIdAndActivityTypeCategoryIdAndStartTimeBetweenOrderByStartTimeAsc(
            String userId, Long categoryId, LocalDateTime from, LocalDateTime to);

    /** Bilan par categorie : JPQL avec deux JOIN et une projection directe dans le DTO. */
    @Query("""
            select new tn.esprit.ms2.dto.CategoryActivityStats(
                       c.id, c.name, count(s), sum(s.durationMinutes), sum(s.distanceMeters),
                       avg(nullif(s.perceivedEffort, 0)))
            from ActivitySession s
            join s.activityType t
            join t.category c
            where s.userId = :userId and s.startTime between :from and :to
            group by c.id, c.name
            order by sum(s.durationMinutes) desc, c.name
            """)
    List<CategoryActivityStats> statsByCategory(@Param("userId") String userId,
                                                @Param("from") LocalDateTime from,
                                                @Param("to") LocalDateTime to);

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
