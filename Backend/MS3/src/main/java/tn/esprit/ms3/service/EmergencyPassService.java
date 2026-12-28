package tn.esprit.ms3.service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms3.entity.EmergencyPass;
import tn.esprit.ms3.repository.EmergencyPassRepository;

@Service
public class EmergencyPassService {

    private final EmergencyPassRepository repository;

    public EmergencyPassService(EmergencyPassRepository repository) {
        this.repository = repository;
    }

    public Optional<EmergencyPass> getByProfileId(Long profileId) {
        return repository.findByProfileId(profileId);
    }

    @Transactional
    public EmergencyPass upsertByProfileId(Long profileId, EmergencyPass payload) {
        EmergencyPass pass = repository.findByProfileId(profileId)
                .orElseGet(() -> {
                    EmergencyPass created = new EmergencyPass();
                    created.setProfileId(profileId);
                    created.setShareToken(generateToken());
                    return created;
                });

        if (pass.getShareToken() == null || pass.getShareToken().isBlank()) {
            pass.setShareToken(generateToken());
        }

        pass.setBloodType(payload.getBloodType());
        pass.setAllergies(payload.getAllergies());
        pass.setTreatments(payload.getTreatments());
        pass.setEmergencyContactName(payload.getEmergencyContactName());
        pass.setEmergencyContactPhone(payload.getEmergencyContactPhone());
        pass.setActive(payload.isActive());
        pass.setExpiresAt(payload.getExpiresAt());

        return repository.save(pass);
    }

    @Transactional
    public Optional<EmergencyPass> rotateToken(Long profileId) {
        return repository.findByProfileId(profileId).map(pass -> {
            pass.setShareToken(generateToken());
            return repository.save(pass);
        });
    }

    public Optional<EmergencyPass> getPublicByToken(String token) {
        return repository.findByShareToken(token)
                .filter(EmergencyPass::isActive)
                .filter(pass -> pass.getExpiresAt() == null || pass.getExpiresAt().isAfter(LocalDateTime.now()));
    }

    private String generateToken() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}