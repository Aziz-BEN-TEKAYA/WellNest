package tn.esprit.ms4.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import tn.esprit.ms4.entity.SleepRecord;

import java.time.LocalDate;
import java.util.Optional;

public interface SleepRecordRepository extends JpaRepository<SleepRecord, Long>, JpaSpecificationExecutor<SleepRecord> {

    Optional<SleepRecord> findByIdAndUserId(Long id, String userId);

    boolean existsByUserIdAndSleepDate(String userId, LocalDate sleepDate);

    boolean existsByUserIdAndSleepDateAndIdNot(String userId, LocalDate sleepDate, Long id);
}
