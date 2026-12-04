package tn.esprit.ms5.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import tn.esprit.ms5.dto.interaction.InteractionCreateRequest;
import tn.esprit.ms5.dto.interaction.InteractionResponse;
import tn.esprit.ms5.service.InteractionService;

/** Echanges sociaux reellement effectues. Pas de modification ni de suppression : seulement creer et consulter. */
@RestController
@RequestMapping("/api")
@Tag(name = "Interactions", description = "Historique des echanges sociaux (visite, appel, visio) du retraite connecte. "
        + "Aucune messagerie. Une interaction n'est jamais modifiee ni supprimee.")
public class InteractionController {

    private final InteractionService interactionService;

    public InteractionController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @PostMapping("/contacts/{contactId}/interactions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Enregistrer une interaction effectuee",
            description = "Saisie manuelle (source MANUAL). Le contact doit etre a vous et actif ; "
                    + "la date ne peut pas etre dans le futur.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Interaction enregistree"),
            @ApiResponse(responseCode = "400", description = "Donnees invalides ou date dans le futur"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Contact introuvable"),
            @ApiResponse(responseCode = "409", description = "Contact desactive")
    })
    public InteractionResponse create(@PathVariable("contactId") Long contactId,
                                      @Valid @RequestBody InteractionCreateRequest request) {
        return interactionService.create(contactId, request);
    }

    @GetMapping("/contacts/{contactId}/interactions")
    @Operation(summary = "Historique des interactions d'un contact",
            description = "De la plus recente a la plus ancienne, meme si le contact est desactive. "
                    + "Periode facultative [from, to[ (fin exclue).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des interactions"),
            @ApiResponse(responseCode = "400", description = "Periode invalide"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Contact introuvable")
    })
    public List<InteractionResponse> listByContact(@PathVariable("contactId") Long contactId,
                                                   @Parameter(description = "Debut de periode inclus, ex. 2026-11-01T00:00:00")
                                                   @RequestParam(name = "from", required = false)
                                                   @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
                                                   @Parameter(description = "Fin de periode exclue, ex. 2026-12-01T00:00:00")
                                                   @RequestParam(name = "to", required = false)
                                                   @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return interactionService.listByContact(contactId, from, to);
    }

    @GetMapping("/interactions/{id}")
    @Operation(summary = "Consulter une interaction")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Interaction trouvee"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Interaction introuvable (ou appartenant a un autre retraite)")
    })
    public InteractionResponse get(@PathVariable("id") Long id) {
        return interactionService.get(id);
    }
}