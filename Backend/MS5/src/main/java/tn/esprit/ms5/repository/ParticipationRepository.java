package tn.esprit.ms5.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.ms5.entity.Participation;
import tn.esprit.ms5.entity.enums.ParticipationStatus;

/** Aucune suppression physique. Les requetes a "join fetch" evitent le probleme N+1 (activite et contact). */
public interface ParticipationRepository extends JpaRepository<Participation, Long> {

    @Query("select p.activity.id from Participation p where p.id = :id")
    Optional<Long> findActivityIdById(@Param("id") Long id);

    @Query("""
            select p from Participation p
            join fetch p.activity a
            left join fetch p.contact c
            where p.id = :id
            """)
    Optional<Participation> findWithActivityById(@Param("id") Long id);

    @Query("""
            select p from Participation p
            join fetch p.activity a
            left join fetch p.contact c
            where a.id = :activityId and p.participantUserId = :userId
            """)
    Optional<Participation> findByActivityAndParticipant(@Param("activityId") Long activityId,
                                                         @Param("userId") String userId);

    @Query("""
            select p from Participation p
            join fetch p.activity a
            left join fetch p.contact c
            where a.id = :activityId
            order by p.requestedAt desc, p.id desc
            """)
    List<Participation> findAllByActivity(@Param("activityId") Long activityId);

    @Query("""
            select p from Participation p
            join fetch p.activity a
            left join fetch p.contact c
            where p.participantUserId = :userId
            order by p.requestedAt desc, p.id desc
            """)
    List<Participation> findAllByParticipant(@Param("userId") String userId);

    boolean existsByActivityIdAndParticipantUserId(Long activityId, String participantUserId);

    boolean existsByActivityIdAndContactId(Long activityId, Long contactId);

    boolean existsByActivityIdAndParticipantUserIdAndStatus(Long activityId, String participantUserId,
                                                            ParticipationStatus status);

    long countByActivityIdAndStatus(Long activityId, ParticipationStatus status);

    /** Comptage groupe pour les compteurs de T3 : une seule requete pour toute une liste d'activites. */
    @Query("""
            select new tn.esprit.ms5.repository.ParticipationCountRow(p.activity.id, p.status, p.origin, count(p))
            from Participation p
            where p.activity.id in :activityIds
            group by p.activity.id, p.status, p.origin
            """)
    List<ParticipationCountRow> countByActivityIds(@Param("activityIds") Collection<Long> activityIds);
}