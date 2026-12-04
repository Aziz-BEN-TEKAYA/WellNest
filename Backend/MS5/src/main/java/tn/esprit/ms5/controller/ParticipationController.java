package tn.esprit.ms5.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import tn.esprit.ms5.dto.participation.InvitationCreateRequest;
import tn.esprit.ms5.dto.participation.ParticipationCreateRequest;
import tn.esprit.ms5.dto.participation.ParticipationResponse;
import tn.esprit.ms5.entity.enums.ParticipationOrigin;
import tn.esprit.ms5.entity.enums.ParticipationStatus;
import tn.esprit.ms5.service.ParticipationService;

/** Demandes, invitations et reponses. Aucune regle metier ici : tout est dans ParticipationService. */
@RestController
@RequestMapping("/api")
@Tag(name = "Participations", description = "Demandes de participation (retraites), invitations (organisateurs) "
        + "et reponses. ADMIN : aucun acces. Aucune participation n'est supprimee.")
public class ParticipationController {

    private final ParticipationService participationService;

    public ParticipationController(ParticipationService participationService) {
        this.participationService = participationService;
    }

    @PostMapping("/activities/{activityId}/participations")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Demander a participer a une activite du catalogue",
            description = "Retraites uniquement. La demande est PENDING ; l'organisateur repond. Corps facultatif.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Demande enregistree"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Activite introuvable (ou INVITATION_ONLY)"),
            @ApiResponse(responseCode = "409", description = "Doublon, organisateur, activite annulee, terminee ou commencee")
    })
    public ParticipationResponse request(@PathVariable("activityId") Long activityId,
                                         @Valid @RequestBody(required = false) ParticipationCreateRequest request) {
        return participationService.requestParticipation(activityId, request);
    }

    @PostMapping("/activities/{activityId}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Inviter une personne a son activite",
            description = "Organisateur uniquement. Retraite : contactId d'un contact de son carnet. "
                    + "Aidant : inviteeUserId d'un retraite qui l'a enregistre comme aidant. Un seul des deux.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Invitation enregistree"),
            @ApiResponse(responseCode = "400", description = "Cible invalide"),
            @ApiResponse(responseCode = "403", description = "Pas l'organisateur, ou role non autorise"),
            @ApiResponse(responseCode = "404", description = "Activite, contact ou retraite introuvable"),
            @ApiResponse(responseCode = "409", description = "Doublon, contact desactive, activite fermee")
    })
    public ParticipationResponse invite(@PathVariable("activityId") Long activityId,
                                        @Valid @RequestBody InvitationCreateRequest request) {
        return participationService.invite(activityId, request);
    }

    @GetMapping("/activities/{activityId}/participations")
    @Operation(summary = "Participations d'une de mes activites",
            description = "Organisateur uniquement. Filtres facultatifs status et origin.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des participations"),
            @ApiResponse(responseCode = "403", description = "Pas l'organisateur (activite CATALOG) ou ADMIN"),
            @ApiResponse(responseCode = "404", description = "Activite introuvable (ou INVITATION_ONLY d'un autre)")
    })
    public List<ParticipationResponse> listForActivity(
            @PathVariable("activityId") Long activityId,
            @RequestParam(name = "status", required = false) ParticipationStatus status,
            @RequestParam(name = "origin", required = false) ParticipationOrigin origin) {
        return participationService.listForActivity(activityId, status, origin);
    }

    @GetMapping("/activities/{activityId}/participations/mine")
    @Operation(summary = "Ma participation a une activite")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Participation trouvee"),
            @ApiResponse(responseCode = "404", description = "Aucune participation de votre part")
    })
    public ParticipationResponse myParticipationForActivity(@PathVariable("activityId") Long activityId) {
        return participationService.getMyParticipationForActivity(activityId);
    }

    @GetMapping("/participations/mine")
    @Operation(summary = "Mon historique de participations et mes invitations recues",
            description = "Filtres facultatifs status et origin (ex. origin=INVITATION&status=PENDING).")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Liste des participations"))
    public List<ParticipationResponse> mine(
            @RequestParam(name = "status", required = false) ParticipationStatus status,
            @RequestParam(name = "origin", required = false) ParticipationOrigin origin) {
        return participationService.listMine(status, origin);
    }

    @GetMapping("/participations/{id}")
    @Operation(summary = "Consulter une participation",
            description = "Visible du participant et de l'organisateur ; 404 pour les autres.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Participation trouvee"),
            @ApiResponse(responseCode = "404", description = "Introuvable ou non visible")
    })
    public ParticipationResponse get(@PathVariable("id") Long id) {
        return participationService.getById(id);
    }

    @PatchMapping("/participations/{id}/accept")
    @Operation(summary = "Accepter une demande ou une invitation",
            description = "Demande : l'organisateur. Invitation : l'invite (ou l'organisateur pour un proche sans compte). "
                    + "Verifie la capacite sous verrou. Avant le debut de l'activite.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Acceptee"),
            @ApiResponse(responseCode = "403", description = "Ce n'est pas a vous de repondre"),
            @ApiResponse(responseCode = "404", description = "Introuvable ou non visible"),
            @ApiResponse(responseCode = "409", description = "Deja traitee, activite complete ou fermee")
    })
    public ParticipationResponse accept(@PathVariable("id") Long id) {
        return participationService.accept(id);
    }

    @PatchMapping("/participations/{id}/reject")
    @Operation(summary = "Refuser une demande ou decliner une invitation")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refusee"),
            @ApiResponse(responseCode = "403", description = "Ce n'est pas a vous de repondre"),
            @ApiResponse(responseCode = "404", description = "Introuvable ou non visible"),
            @ApiResponse(responseCode = "409", description = "Deja traitee ou activite fermee")
    })
    public ParticipationResponse reject(@PathVariable("id") Long id) {
        return participationService.reject(id);
    }

    @PatchMapping("/participations/{id}/cancel")
    @Operation(summary = "Annuler une participation",
            description = "Le participant se desiste (PENDING ou ACCEPTED) ; l'organisateur retire une INVITATION. "
                    + "Deja annulee : 200 sans changement.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Annulee (ou deja annulee)"),
            @ApiResponse(responseCode = "403", description = "Non autorise a annuler"),
            @ApiResponse(responseCode = "404", description = "Introuvable ou non visible"),
            @ApiResponse(responseCode = "409", description = "Refusee, ou activite deja commencee")
    })
    public ParticipationResponse cancel(@PathVariable("id") Long id) {
        return participationService.cancel(id);
    }
}