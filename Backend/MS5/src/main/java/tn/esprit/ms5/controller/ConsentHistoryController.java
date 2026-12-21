package tn.esprit.ms5.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import tn.esprit.ms5.dto.consent.ConsentHistoryResponse;
import tn.esprit.ms5.service.ConsentHistoryService;

/** Historique de consentement : LECTURE SEULE. Volontairement, une seule route GET. */
@RestController
@RequestMapping("/api/contacts/{id}/consent-history")
@Tag(name = "Historique de consentement",
        description = "Trace en ajout seul des octrois et revocations. Aucune modification ni suppression possible.")
public class ConsentHistoryController {

    private final ConsentHistoryService historyService;

    public ConsentHistoryController(ConsentHistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping
    @Operation(summary = "Consulter l'historique de consentement d'un contact",
            description = "Toutes categories confondues, du plus recent au plus ancien.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Historique (liste vide si aucun consentement)"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Contact introuvable")
    })
    public List<ConsentHistoryResponse> list(@PathVariable("id") Long contactId) {
        return historyService.list(contactId);
    }
}