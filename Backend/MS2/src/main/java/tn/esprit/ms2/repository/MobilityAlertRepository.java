package tn.esprit.ms2.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.ms2.entity.MobilityAlert;
import tn.esprit.ms2.entity.enums.AlertStatus;

import tn.esprit.ms2.entity.enums.AlertType;

import java.time.LocalDate;
import java.util.List;

public interface MobilityAlertRepository extends JpaRepository<MobilityAlert, Long> {

    List<MobilityAlert> findByUserIdOrderByDetectedOnDesc(String userId);

    List<MobilityAlert> findByUserIdAndStatusOrderByDetectedOnDesc(String userId, AlertStatus status);

    /** Evite de lever deux fois la meme alerte le meme jour (tache planifiee relancee). */
    boolean existsByUserIdAndDetectedOnAndAlertType(String userId, LocalDate detectedOn, AlertType alertType);
}
