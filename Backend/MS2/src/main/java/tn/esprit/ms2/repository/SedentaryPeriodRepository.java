package tn.esprit.ms2.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.ms2.entity.SedentaryPeriod;

import java.time.LocalDateTime;
import java.util.List;

public interface SedentaryPeriodRepository extends JpaRepository<SedentaryPeriod, Long> {

    List<SedentaryPeriod> findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(String userId,
                                                                             LocalDateTime from,
                                                                             LocalDateTime to);

    /** Periodes saisies avec une duree mais sans heure de fin (completees par une tache planifiee). */
    List<SedentaryPeriod> findByEndTimeIsNullAndDurationMinutesGreaterThan(int minutes);
}
