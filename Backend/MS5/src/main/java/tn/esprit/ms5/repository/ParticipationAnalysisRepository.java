package tn.esprit.ms5.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.esprit.ms5.entity.ParticipationAnalysis;

/** Toujours filtre par ownerId : un retraite ne voit que ses analyses. */
public interface ParticipationAnalysisRepository extends JpaRepository<ParticipationAnalysis, Long> {

    Optional<ParticipationAnalysis> findByOwnerIdAndPeriodEndAndWindowDays(String ownerId, LocalDate periodEnd,
                                                                           Integer windowDays);

    Optional<ParticipationAnalysis> findFirstByOwnerIdOrderByPeriodEndDescComputedAtDesc(String ownerId);

    List<ParticipationAnalysis> findByOwnerIdOrderByPeriodEndDescIdDesc(String ownerId);
}