package tn.esprit.ms5.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.ms5.entity.Interaction;

/**
 * Filtre toujours par ownerId. Les interactions ne sont ni modifiees ni supprimees : le service
 * n'utilise que save et les recherches.
 */
public interface InteractionRepository extends JpaRepository<Interaction, Long> {

    Optional<Interaction> findByIdAndOwnerId(Long id, String ownerId);

    /** Interactions d'un contact dont la date est dans [from, to[, de la plus recente a la plus ancienne. */
    @Query("""
            select i from Interaction i
            where i.contact.id = :contactId and i.ownerId = :ownerId
              and i.occurredAt >= :from and i.occurredAt < :to
            order by i.occurredAt desc, i.id desc
            """)
    List<Interaction> search(@Param("contactId") Long contactId, @Param("ownerId") String ownerId,
                             @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
    /** T5 : evite de recreer une interaction derivee deja existante (idempotence de la cloture). */
    boolean existsByParticipationId(Long participationId);

    /** Export IA : (ownerId, occurredAt) des echanges reels anterieurs a "before". */
    @Query("""
            select i.ownerId, i.occurredAt from Interaction i
            where i.occurredAt < :before
              and i.source <> tn.esprit.ms5.entity.enums.DataSource.ALERT
            order by i.ownerId asc, i.occurredAt asc
            """)
    List<Object[]> findRealExchangesBefore(@Param("before") LocalDateTime before);

    /** Echanges sociaux de la periode : les alertes (source ALERT) ne sont pas comptees. */
    @Query("""
            select count(i) from Interaction i
            where i.ownerId = :ownerId and i.occurredAt >= :from and i.occurredAt < :to
              and i.source <> tn.esprit.ms5.entity.enums.DataSource.ALERT
            """)
    long countInRange(@Param("ownerId") String ownerId, @Param("from") LocalDateTime from,
                      @Param("to") LocalDateTime to);

    /** T5 : interactions liees a une visite. */
    @Query("""
            select count(i) from Interaction i
            where i.ownerId = :ownerId and i.occurredAt >= :from and i.occurredAt < :to
              and i.visit is not null
            """)
    long countVisitsInRange(@Param("ownerId") String ownerId, @Param("from") LocalDateTime from,
                            @Param("to") LocalDateTime to);

    /** T5 : interactions liees a une participation. */
    @Query("""
            select count(i) from Interaction i
            where i.ownerId = :ownerId and i.occurredAt >= :from and i.occurredAt < :to
              and i.participation is not null
            """)
    long countActivitiesInRange(@Param("ownerId") String ownerId, @Param("from") LocalDateTime from,
                                @Param("to") LocalDateTime to);}
