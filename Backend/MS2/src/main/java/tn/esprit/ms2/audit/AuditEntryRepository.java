package tn.esprit.ms2.audit;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, Long> {

    List<AuditEntry> findAllByOrderByOccurredAtDescIdDesc(Pageable page);

    List<AuditEntry> findByResourceOrderByOccurredAtDescIdDesc(String resource, Pageable page);

    /** Nombre d'operations et d'echecs par ressource (tableau de bord de l'administrateur). */
    @Query("""
            select a.resource as resource, count(a) as operations,
                   sum(case when a.success = false then 1 else 0 end) as failures
            from AuditEntry a
            group by a.resource
            order by count(a) desc
            """)
    List<ResourceActivity> countByResource();

    interface ResourceActivity {
        String getResource();

        Long getOperations();

        Long getFailures();
    }
}
