package tn.esprit.ms3.service;

import tn.esprit.ms3.dto.EmergencyPassRequest;
import java.security.SecureRandom;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.HexFormat;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms3.entity.EmergencyPass;
import tn.esprit.ms3.repository.EmergencyPassRepository;

@Service
public class EmergencyPassService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmergencyPassRepository repository;

    public EmergencyPassService(EmergencyPassRepository repository) {
        this.repository = repository;
    }

    public Optional<EmergencyPass> getByProfileId(Long profileId) {
        return repository.findByProfileId(profileId);
    }

    @Transactional
    public EmergencyPass upsertByProfileId(Long profileId, EmergencyPassRequest payload) {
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

        pass.setBloodType(payload.bloodType());
        pass.setAllergies(payload.allergies());
        pass.setTreatments(payload.treatments());
        pass.setEmergencyContactName(payload.emergencyContactName());
        pass.setEmergencyContactPhone(payload.emergencyContactPhone());
        pass.setActive(payload.active());
        pass.setExpiresAt(payload.expiresAt());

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

    /** 32 octets aleatoires (SecureRandom) : 64 caracteres, la taille de la colonne share_token. */
    private String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}