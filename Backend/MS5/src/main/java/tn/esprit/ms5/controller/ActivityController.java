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
import tn.esprit.ms5.dto.activity.ActivityCreateRequest;
import tn.esprit.ms5.dto.activity.ActivityResponse;
import tn.esprit.ms5.dto.activity.ActivityUpdateRequest;
import tn.esprit.ms5.entity.enums.ActivityCategory;
import tn.esprit.ms5.entity.enums.ActivityType;
import tn.esprit.ms5.service.ActivityService;

/** Activites sociales. Aucune regle metier ici : tout est dans ActivityService. */
@RestController
@RequestMapping("/api/activities")
@Tag(name = "Activites", description = "Catalogue d'activites sociales (roles RETIREE, CAREGIVER, SPECIALIST ; "
        + "ADMIN : annulation seulement). Dates en heure de Tunis, format 2026-12-20T15:00:00. "
        + "Aucune activite n'est supprimee.")
public class ActivityController {

    private final ActivityService activityService;

    public ActivityController(ActivityService activityService) {
        this.activityService = activityService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Creer une activite",
            description = "L'organisateur est l'utilisateur connecte. Debut dans le futur, fin apres le debut. "
                    + "Un specialiste ne peut creer que des activites CATALOG.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Activite creee"),
            @ApiResponse(responseCode = "400", description = "Donnees invalides ou debut dans le passe"),
            @ApiResponse(responseCode = "403", description = "ADMIN, ou specialiste demandant INVITATION_ONLY")
    })
    public ActivityResponse create(@Valid @RequestBody ActivityCreateRequest request) {
        return activityService.createActivity(request);
    }

    @GetMapping("/upcoming")
    @Operation(summary = "Activites du catalogue a venir",
            description = "CATALOG, non annulees, debut dans le futur, triees par debut croissant. "
                    + "Filtres facultatifs ; periode [from, to[ sur la date de debut.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des activites"),
            @ApiResponse(responseCode = "400", description = "Filtre ou periode invalide"),
            @ApiResponse(responseCode = "403", description = "ADMIN")
    })
    public List<ActivityResponse> upcoming(
            @Parameter(description = "Thematique") @RequestParam(name = "category", required = false) ActivityCategory category,
            @Parameter(description = "Format") @RequestParam(name = "type", required = false) ActivityType type,
            @Parameter(description = "Ville (insensible a la casse)") @RequestParam(name = "city", required = false) String city,
            @Parameter(description = "Debut de periode inclus, ex. 2026-12-01T00:00:00")
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @Parameter(description = "Fin de periode exclue, ex. 2027-01-01T00:00:00")
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return activityService.getUpcomingActivities(category, type, city, from, to);
    }

    @GetMapping("/past")
    @Operation(summary = "Activites du catalogue passees",
            description = "CATALOG, non annulees, fin dans le passe, triees par fin decroissante. "
                    + "Filtres facultatifs ; periode [from, to[ sur la date de fin.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des activites"),
            @ApiResponse(responseCode = "400", description = "Filtre ou periode invalide"),
            @ApiResponse(responseCode = "403", description = "ADMIN")
    })
    public List<ActivityResponse> past(
            @Parameter(description = "Thematique") @RequestParam(name = "category", required = false) ActivityCategory category,
            @Parameter(description = "Format") @RequestParam(name = "type", required = false) ActivityType type,
            @Parameter(description = "Ville (insensible a la casse)") @RequestParam(name = "city", required = false) String city,
            @Parameter(description = "Debut de periode inclus") @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @Parameter(description = "Fin de periode exclue") @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return activityService.getPastActivities(category, type, city, from, to);
    }

    @GetMapping("/mine")
    @Operation(summary = "Mes activites organisees",
            description = "Toutes les activites de l'utilisateur connecte, y compris INVITATION_ONLY et annulees.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des activites"),
            @ApiResponse(responseCode = "403", description = "ADMIN")
    })
    public List<ActivityResponse> mine() {
        return activityService.getMyActivities();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une activite",
            description = "INVITATION_ONLY : visible uniquement de son organisateur (404 pour les autres).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Activite trouvee"),
            @ApiResponse(responseCode = "403", description = "ADMIN"),
            @ApiResponse(responseCode = "404", description = "Activite introuvable ou non visible")
    })
    public ActivityResponse get(@PathVariable("id") Long id) {
        return activityService.getActivityById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier une activite planifiee",
            description = "Organisateur uniquement. Envoyer la 'version' lue dans la reponse (verrouillage optimiste). "
                    + "Organisateur, visibilite et statut ne sont pas modifiables.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Activite modifiee"),
            @ApiResponse(responseCode = "400", description = "Donnees invalides ou nouveau debut dans le passe"),
            @ApiResponse(responseCode = "403", description = "Pas l'organisateur (activite CATALOG) ou ADMIN"),
            @ApiResponse(responseCode = "404", description = "Activite introuvable (ou INVITATION_ONLY d'un autre)"),
            @ApiResponse(responseCode = "409", description = "Version obsolete, activite terminee ou annulee")
    })
    public ActivityResponse update(@PathVariable("id") Long id, @Valid @RequestBody ActivityUpdateRequest request) {
        return activityService.updateActivity(id, request);
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Annuler une activite",
            description = "Organisateur ou ADMIN, avant la fin de l'activite. Deja annulee : 200 sans changement.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Activite annulee (ou deja annulee)"),
            @ApiResponse(responseCode = "403", description = "Ni organisateur ni ADMIN (activite CATALOG)"),
            @ApiResponse(responseCode = "404", description = "Activite introuvable (ou INVITATION_ONLY d'un autre)"),
            @ApiResponse(responseCode = "409", description = "Activite terminee")
    })
    public ActivityResponse cancel(@PathVariable("id") Long id) {
        return activityService.cancelActivity(id);
    }
}