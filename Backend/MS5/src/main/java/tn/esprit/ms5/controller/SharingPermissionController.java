package tn.esprit.ms5.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import tn.esprit.ms5.dto.permission.SharingPermissionRequest;
import tn.esprit.ms5.dto.permission.SharingPermissionResponse;
import tn.esprit.ms5.entity.enums.DataCategory;
import tn.esprit.ms5.service.SharingPermissionService;

/** Permissions de partage d'un contact, par categorie de donnees. Aucune regle metier ici. */
@RestController
@RequestMapping("/api/contacts/{id}/permissions")
@Tag(name = "Permissions de partage",
        description = "Consentement explicite, par categorie et revocable. Un contact n'a aucun droit sans permission accordee.")
public class SharingPermissionController {

    private final SharingPermissionService permissionService;

    public SharingPermissionController(SharingPermissionService permissionService) {
        this.permissionService = permissionService;
    }

    @GetMapping
    @Operation(summary = "Lister les permissions d'un contact",
            description = "Renvoie les permissions existantes. Une categorie absente de la liste equivaut a non accordee.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des permissions"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Contact introuvable")
    })
    public List<SharingPermissionResponse> list(@PathVariable("id") Long contactId) {
        return permissionService.list(contactId);
    }

    @PutMapping("/{category}")
    @Operation(summary = "Accorder ou revoquer la permission d'une categorie",
            description = "Corps : {\"granted\": true} pour accorder, {\"granted\": false} pour revoquer. "
                    + "Sans changement d'etat, rien n'est ecrit ni historise. "
                    + "Categories : HEALTH_PROFILE, PHYSICAL_ACTIVITY, NUTRITION, SLEEP_WELLNESS, SOCIAL_ACTIVITY, HOME_SAFETY.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Etat de la permission apres l'operation"),
            @ApiResponse(responseCode = "400", description = "Categorie ou corps invalide"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Contact introuvable"),
            @ApiResponse(responseCode = "409", description = "Contact desactive ou sans compte lie")
    })
    public SharingPermissionResponse setPermission(@PathVariable("id") Long contactId,
                                                   @PathVariable("category") DataCategory category,
                                                   @Valid @RequestBody SharingPermissionRequest request) {
        return permissionService.setPermission(contactId, category, request);
    }
}