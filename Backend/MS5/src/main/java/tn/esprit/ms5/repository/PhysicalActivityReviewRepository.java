package tn.esprit.ms5.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.ms5.entity.PhysicalActivityReview;

public interface PhysicalActivityReviewRepository extends JpaRepository<PhysicalActivityReview, Long> {

    Optional<PhysicalActivityReview> findBySessionId(Long sessionId);

    List<PhysicalActivityReview> findTop3ByActivityTypeIdAndCommentIsNotNullOrderByReviewedAtDesc(Long activityTypeId);

    @Query("""
            select new tn.esprit.ms5.repository.ActivityTypeStats(
                r.activityTypeId, max(r.activityType), max(r.category), avg(r.rating), count(r),
                sum(case when r.recommended = true then 1 else 0 end))
            from PhysicalActivityReview r
            group by r.activityTypeId
            order by avg(r.rating) desc, count(r) desc, r.activityTypeId asc
            """)
    List<ActivityTypeStats> statsByType();

    @Query("""
            select new tn.esprit.ms5.repository.CircleActivityStats(
                r.activityTypeId, max(r.activityType), count(distinct r.userId), avg(r.rating))
            from PhysicalActivityReview r
            where r.userId in :userIds and r.rating >= 4 and r.recommended = true
            group by r.activityTypeId
            order by count(distinct r.userId) desc, avg(r.rating) desc, r.activityTypeId asc
            """)
    List<CircleActivityStats> lovedBy(@Param("userIds") Collection<String> userIds);
}
