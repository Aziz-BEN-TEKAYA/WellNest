package tn.esprit.ms2.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.ms2.audit.AuditEntry;
import tn.esprit.ms2.audit.AuditEntryRepository;
import tn.esprit.ms2.audit.AuditService;

import java.util.List;

/** Journal d'audit rempli automatiquement par AuditAspect (reserve a ADMIN, voir SecurityConfig). */
@RestController
@RequestMapping("/api/v1/activity/audit")
@RequiredArgsConstructor
@Tag(name = "Audit", description = "Qui a modifie quoi (rempli par Spring AOP) - administrateur")
public class AuditController {

    private final AuditService auditService;

    @GetMapping
    @Operation(summary = "Dernieres operations", description = "Creations, modifications, suppressions, reussies ou non")
    public List<AuditEntry> latest(
            @Parameter(description = "Ressource, ex. MobilityAlert") @RequestParam(required = false) String resource,
            @RequestParam(defaultValue = "50") int limit) {
        return auditService.latest(resource, limit);
    }

    @GetMapping("/stats")
    @Operation(summary = "Operations et echecs par ressource")
    public List<AuditEntryRepository.ResourceActivity> statistics() {
        return auditService.statistics();
    }
}
