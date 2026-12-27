package tn.esprit.ms5.repository;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.ms5.entity.PoorNight;

public interface PoorNightRepository extends JpaRepository<PoorNight, Long> {

    boolean existsBySleepRecordId(Long sleepRecordId);

    boolean existsByUserIdAndAlertTriggeredTrueAndSleepDateBetween(String userId, LocalDate from, LocalDate to);

    @Query("""
            select count(distinct n.sleepDate) from PoorNight n
            where n.userId = :userId and n.sleepDate between :from and :to
            """)
    long countNights(@Param("userId") String userId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
