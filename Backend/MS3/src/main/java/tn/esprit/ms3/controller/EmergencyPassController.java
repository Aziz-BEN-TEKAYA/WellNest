package tn.esprit.ms3.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.ms3.entity.EmergencyPass;
import tn.esprit.ms3.service.EmergencyPassService;

@RestController
@RequestMapping("/api/health")
public class EmergencyPassController {

    private final EmergencyPassService service;

    public EmergencyPassController(EmergencyPassService service) {
        this.service = service;
    }

    @GetMapping("/profiles/{profileId}/emergency-pass")
    public ResponseEntity<EmergencyPass> getByProfile(@PathVariable Long profileId) {
        return service.getByProfileId(profileId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/profiles/{profileId}/emergency-pass")
    public ResponseEntity<EmergencyPass> upsertByProfile(
            @PathVariable Long profileId,
            @RequestBody EmergencyPass payload
    ) {
        return ResponseEntity.ok(service.upsertByProfileId(profileId, payload));
    }

    @PostMapping("/profiles/{profileId}/emergency-pass/rotate-token")
    public ResponseEntity<EmergencyPass> rotateToken(@PathVariable Long profileId) {
        return service.rotateToken(profileId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/emergency-pass/{token}")
    public ResponseEntity<EmergencyPass> getPublicByToken(@PathVariable String token) {
        return service.getPublicByToken(token)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}