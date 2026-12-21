package tn.esprit.ms5.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.ms5.entity.Review;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByParticipationId(Long participationId);

    @Query("""
            select r from Review r
            join fetch r.participation p
            join fetch p.activity a
            where r.id = :id
            """)
    Optional<Review> findWithParticipationById(@Param("id") Long id);

    @Query("""
            select r from Review r
            join fetch r.participation p
            join fetch p.activity a
            where a.id = :activityId
            order by r.createdAt desc, r.id desc
            """)
    List<Review> findAllByActivity(@Param("activityId") Long activityId);

    @Query("""
            select r from Review r
            join fetch r.participation p
            join fetch p.activity a
            where p.participantUserId = :userId
            order by r.createdAt desc, r.id desc
            """)
    List<Review> findAllByAuthor(@Param("userId") String userId);

    @Query("""
            select new tn.esprit.ms5.repository.ReviewCountRow(p.activity.id, count(r))
            from Review r join r.participation p
            where p.activity.id in :activityIds
            group by p.activity.id
            """)
    List<ReviewCountRow> countByActivityIds(@Param("activityIds") Collection<Long> activityIds);
}