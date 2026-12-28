package tn.esprit.ms3.controller;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.ms3.audit.AuditedRead;
import tn.esprit.ms3.config.HealthAccess;
import tn.esprit.ms3.dto.EmergencyPassPublic;
import tn.esprit.ms3.dto.EmergencyPassRequest;
import tn.esprit.ms3.entity.EmergencyPass;
import tn.esprit.ms3.service.EmergencyPassService;

/** Passeport d'urgence : fiche partagee par QR code (groupe sanguin, allergies, traitements, contact). */
@RestController
@RequestMapping("/api/health")
public class EmergencyPassController {

    private final EmergencyPassService service;
    private final HealthAccess access;   // un(e) retraite(e) n'accede qu'a son propre passeport

    public EmergencyPassController(EmergencyPassService service, HealthAccess access) {
        this.service = service;
        this.access = access;
    }

    @Operation(summary = "Lire le passeport d'urgence d'un profil")
    @GetMapping("/profiles/{profileId}/emergency-pass")
    @AuditedRead("Passeport d'urgence")
    public ResponseEntity<EmergencyPass> getByProfile(@PathVariable Long profileId) {
        access.requireProfile(profileId);
        return service.getByProfileId(profileId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Creer ou modifier le passeport d'urgence")
    @PutMapping("/profiles/{profileId}/emergency-pass")
    public ResponseEntity<EmergencyPass> upsertByProfile(@PathVariable Long profileId,
                                                         @Valid @RequestBody EmergencyPassRequest payload) {
        access.requireProfile(profileId);
        return ResponseEntity.ok(service.upsertByProfileId(profileId, payload));
    }

    @Operation(summary = "Changer le lien du QR code (l'ancien ne marche plus)")
    @PostMapping("/profiles/{profileId}/emergency-pass/rotate-token")
    public ResponseEntity<EmergencyPass> rotateToken(@PathVariable Long profileId) {
        access.requireProfile(profileId);
        return service.rotateToken(profileId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** Lien du QR code : sans connexion, et seulement les informations utiles aux secours. */
    @Operation(summary = "Lien public du QR code (sans connexion)")
    @GetMapping("/emergency-pass/{token}")
    public ResponseEntity<EmergencyPassPublic> getPublicByToken(@PathVariable String token) {
        return service.getPublicByToken(token)
                .map(EmergencyPassPublic::of)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
