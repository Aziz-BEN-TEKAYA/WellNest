package tn.esprit.ms3.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.ms3.entity.EmergencyPass;

public interface EmergencyPassRepository extends JpaRepository<EmergencyPass, Long> {
    Optional<EmergencyPass> findByProfileId(Long profileId);

    Optional<EmergencyPass> findByShareToken(String shareToken);
}