package tn.esprit.ms3.audit;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AccessLogRepository extends JpaRepository<AccessLog, Long> {

    /** Consultations des donnees d'un senior par d'AUTRES personnes, les plus recentes d'abord. */
    @Query("""
            select l from AccessLog l
            where l.targetUserId = :userId and l.actorId <> :userId
            order by l.accessedAt desc
            """)
    List<AccessLog> byOthers(@Param("userId") String userId, Pageable page);
}
