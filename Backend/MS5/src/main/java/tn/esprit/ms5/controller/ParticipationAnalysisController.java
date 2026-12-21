package tn.esprit.ms5.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import tn.esprit.ms5.dto.analysis.ParticipationAnalysisResponse;
import tn.esprit.ms5.service.ParticipationAnalysisService;

/** Analyse de participation sociale : toujours celle du retraite connecte, aucun identifiant dans l'URL. */
@RestController
@RequestMapping("/api/participation-analyses/me")
@Tag(name = "Analyse de participation", description = "Evolution de la frequence des interactions enregistrees "
        + "du retraite connecte (fenetre 30 jours, reference 90 jours, seuil +-10 %). Pas un diagnostic.")
public class ParticipationAnalysisController {

    private final ParticipationAnalysisService service;

    public ParticipationAnalysisController(ParticipationAnalysisService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Derniere analyse")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Derniere analyse"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Aucune analyse : lancer le recalcul")
    })
    public ParticipationAnalysisResponse latest() {
        return service.getLatest();
    }

    @GetMapping("/history")
    @Operation(summary = "Historique des analyses", description = "Du plus recent au plus ancien.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste (eventuellement vide)"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE")
    })
    public List<ParticipationAnalysisResponse> history() {
        return service.history();
    }

    @PostMapping("/recompute")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Recalculer mon analyse",
            description = "Calcule l'analyse du jour ; la met a jour si elle existe deja (pas de doublon).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Analyse calculee"),
            @ApiResponse(responseCode = "400", description = "windowDays different de 30"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "409", description = "Recalcul simultane")
    })
    public ParticipationAnalysisResponse recompute(
            @Parameter(description = "Fenetre en jours ; seule la valeur 30 est acceptee (defaut 30)")
            @RequestParam(name = "windowDays", required = false) Integer windowDays) {
        return service.recompute(windowDays);
    }
}