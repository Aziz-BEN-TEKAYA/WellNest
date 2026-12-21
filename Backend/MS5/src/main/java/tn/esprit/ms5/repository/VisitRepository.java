package tn.esprit.ms5.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.ms5.entity.Visit;
import tn.esprit.ms5.entity.enums.VisitStatus;

/**
 * Toutes les recherches filtrent par ownerId : un retraite ne voit jamais les visites d'un autre.
 * Aucune suppression physique : le service n'appelle jamais delete.
 */
public interface VisitRepository extends JpaRepository<Visit, Long> {

    Optional<Visit> findByIdAndOwnerId(Long id, String ownerId);

    /** Visites d'un contact dont le debut est dans [from, to[, de la plus proche a la plus lointaine. */
    @Query("""
            select v from Visit v
            where v.contact.id = :contactId and v.ownerId = :ownerId
              and v.scheduledStart >= :from and v.scheduledStart < :to
            order by v.scheduledStart asc, v.id asc
            """)
    List<Visit> search(@Param("contactId") Long contactId, @Param("ownerId") String ownerId,
                       @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Utilise a la desactivation d'un contact : visites futures encore PLANNED a annuler. */
    List<Visit> findByContactIdAndStatusAndScheduledStartAfter(Long contactId, VisitStatus status,
                                                               LocalDateTime after);
}