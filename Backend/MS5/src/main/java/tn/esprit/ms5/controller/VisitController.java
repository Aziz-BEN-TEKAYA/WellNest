package tn.esprit.ms5.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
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
import tn.esprit.ms5.dto.visit.VisitCreateRequest;
import tn.esprit.ms5.dto.visit.VisitResponse;
import tn.esprit.ms5.dto.visit.VisitUpdateRequest;
import tn.esprit.ms5.service.VisitService;

/** Visites planifiees avec un contact. Aucune regle metier ici : tout est dans VisitService. */
@RestController
@RequestMapping("/api")
@Tag(name = "Visites", description = "Calendrier des visites du retraite connecte (role RETIREE). "
        + "Dates en heure de Tunis, format 2026-12-20T15:00:00. Aucune visite n'est supprimee.")
public class VisitController {

    private final VisitService visitService;

    public VisitController(VisitService visitService) {
        this.visitService = visitService;
    }

    @PostMapping("/contacts/{contactId}/visits")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Planifier une visite avec un contact",
            description = "Le contact doit etre a vous et actif. Le debut doit etre dans le futur.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Visite planifiee"),
            @ApiResponse(responseCode = "400", description = "Donnees invalides ou debut dans le passe"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Contact introuvable"),
            @ApiResponse(responseCode = "409", description = "Contact desactive")
    })
    public VisitResponse create(@PathVariable("contactId") Long contactId,
                                @Valid @RequestBody VisitCreateRequest request) {
        return visitService.create(contactId, request);
    }

    @GetMapping("/contacts/{contactId}/visits")
    @Operation(summary = "Lister les visites d'un contact",
            description = "Triees par date de debut. Periode facultative [from, to[ (fin exclue).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des visites"),
            @ApiResponse(responseCode = "400", description = "Periode invalide"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Contact introuvable")
    })
    public List<VisitResponse> listByContact(@PathVariable("contactId") Long contactId,
                                             @Parameter(description = "Debut de periode inclus, ex. 2026-12-01T00:00:00")
                                             @RequestParam(name = "from", required = false)
                                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
                                             @Parameter(description = "Fin de periode exclue, ex. 2027-01-01T00:00:00")
                                             @RequestParam(name = "to", required = false)
                                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return visitService.listByContact(contactId, from, to);
    }

    @GetMapping("/visits/{id}")
    @Operation(summary = "Consulter une visite")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Visite trouvee"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Visite introuvable (ou appartenant a un autre retraite)")
    })
    public VisitResponse get(@PathVariable("id") Long id) {
        return visitService.get(id);
    }

    @PutMapping("/visits/{id}")
    @Operation(summary = "Modifier une visite planifiee",
            description = "Seule une visite PLANNED d'un contact actif peut etre modifiee. "
                    + "Un nouveau debut doit etre dans le futur.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Visite modifiee"),
            @ApiResponse(responseCode = "400", description = "Donnees invalides ou nouveau debut dans le passe"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Visite introuvable"),
            @ApiResponse(responseCode = "409", description = "Visite terminee ou annulee, ou contact desactive")
    })
    public VisitResponse update(@PathVariable("id") Long id, @Valid @RequestBody VisitUpdateRequest request) {
        return visitService.update(id, request);
    }

    @PatchMapping("/visits/{id}/cancel")
    @Operation(summary = "Annuler une visite planifiee",
            description = "Deja annulee : aucune operation. Une visite terminee ne peut pas etre annulee.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Visite annulee"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Visite introuvable"),
            @ApiResponse(responseCode = "409", description = "Visite deja terminee")
    })
    public VisitResponse cancel(@PathVariable("id") Long id) {
        return visitService.cancel(id);
    }

    @PatchMapping("/visits/{id}/complete")
    @Operation(summary = "Marquer une visite comme effectuee",
            description = "Possible seulement apres le debut de la visite. Cree une interaction derivee "
                    + "(IN_PERSON, source DERIVED). Deja terminee : aucune operation, pas de seconde interaction.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Visite terminee"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Visite introuvable"),
            @ApiResponse(responseCode = "409", description = "Visite annulee, pas encore commencee ou contact desactive")
    })
    public VisitResponse complete(@PathVariable("id") Long id) {
        return visitService.complete(id);
    }
}