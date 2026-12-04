package tn.esprit.ms5.repository;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import tn.esprit.ms5.entity.Activity;

/** Aucune suppression physique : le service n'appelle jamais delete. */
public interface ActivityRepository extends JpaRepository<Activity, Long>, JpaSpecificationExecutor<Activity> {

    /** Activites organisees par un utilisateur (tous statuts, toutes visibilites), la plus recente d'abord. */
    List<Activity> findByOrganizerIdOrderByStartDateTimeDescIdDesc(String organizerId);

    /**
     * T4 : verrouille la ligne de l'activite (SELECT ... FOR UPDATE) jusqu'a la fin de la transaction.
     * Sert a serialiser les acceptations : deux acceptations simultanees ne peuvent pas depasser la capacite.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Activity a where a.id = :id")
    Optional<Activity> findByIdForUpdate(@Param("id") Long id);
    /** T5 : activites SCHEDULED dont la fin est atteinte (fin <= maintenant), les plus anciennes d'abord. */
    @Query("""
            select a.id from Activity a
            where a.status = tn.esprit.ms5.entity.enums.ActivityStatus.SCHEDULED
              and a.endDateTime <= :now
            order by a.endDateTime asc, a.id asc
            """)
    List<Long> findClosableIds(@Param("now") LocalDateTime now);}