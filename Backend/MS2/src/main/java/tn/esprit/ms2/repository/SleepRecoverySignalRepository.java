package tn.esprit.ms2.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.ms2.entity.SleepRecoverySignal;

import java.time.LocalDate;
import java.util.List;

public interface SleepRecoverySignalRepository extends JpaRepository<SleepRecoverySignal, Long> {

    boolean existsByEventId(String eventId);

    List<SleepRecoverySignal> findByUserIdAndSleepDateBetweenOrderBySleepDateDesc(String userId, LocalDate from, LocalDate to);
}
