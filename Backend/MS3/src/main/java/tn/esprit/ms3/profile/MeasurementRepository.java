package tn.esprit.ms3.profile;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/** Requetes JPQL sur les mesures, filtrees par le userId du senior (jointure sur le profil). */
public interface MeasurementRepository extends JpaRepository<Measurement, Long> {

    /** Mesures d'un type, la plus recente d'abord (avec PageRequest.of(0, 1) : la derniere seulement). */
    @Query("""
            select m from Measurement m
            where m.profile.userId = :userId and m.type = :type
            order by m.timestamp desc
            """)
    List<Measurement> latestOfType(@Param("userId") String userId, @Param("type") MeasurementType type, Pageable page);

    /** Mesures dans un statut donne depuis une date (ex. TO_WATCH sur 7 jours, lu par MS2). */
    @Query("""
            select m from Measurement m
            where m.profile.userId = :userId and m.status = :status and m.timestamp >= :since
            order by m.timestamp desc
            """)
    List<Measurement> withStatusSince(@Param("userId") String userId, @Param("status") MeasurementStatus status,
                                      @Param("since") LocalDateTime since);
}
