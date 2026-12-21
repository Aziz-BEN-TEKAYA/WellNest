package tn.esprit.ms5.controller;

import java.util.List;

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
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import tn.esprit.ms5.dto.contact.ContactCreateRequest;
import tn.esprit.ms5.dto.contact.ContactResponse;
import tn.esprit.ms5.dto.contact.ContactUpdateRequest;
import tn.esprit.ms5.service.ContactService;

/**
 * Contacts d'un retraite. Ce controller ne contient aucune regle metier : il delegue au service,
 * qui verifie le role RETIREE et la propriete du contact.
 */
@RestController
@RequestMapping("/api/contacts")
@Tag(name = "Contacts", description = "Gestion des proches et contacts du retraite connecte (role RETIREE uniquement). "
        + "Un contact n'est jamais supprime : il est desactive.")
public class ContactController {

    private final ContactService contactService;

    public ContactController(ContactService contactService) {
        this.contactService = contactService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Creer un contact",
            description = "Le proprietaire est toujours le retraite connecte. Telephone ou e-mail obligatoire.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Contact cree"),
            @ApiResponse(responseCode = "400", description = "Donnees invalides"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "409", description = "E-mail deja utilise par un contact actif")
    })
    public ContactResponse create(@Valid @RequestBody ContactCreateRequest request) {
        return contactService.create(request);
    }

    @GetMapping
    @Operation(summary = "Lister mes contacts",
            description = "Contacts actifs par defaut, tries par nom. includeInactive=true ajoute les contacts desactives.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des contacts"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE")
    })
    public List<ContactResponse> list(
            @RequestParam(name = "includeInactive", defaultValue = "false") boolean includeInactive) {
        return contactService.list(includeInactive);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un contact",
            description = "Un contact inexistant ou appartenant a un autre retraite renvoie 404.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Contact trouve"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Contact introuvable")
    })
    public ContactResponse get(@PathVariable("id") Long id) {
        return contactService.get(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un contact actif",
            description = "Un contact desactive ne peut pas etre modifie.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Contact modifie"),
            @ApiResponse(responseCode = "400", description = "Donnees invalides"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Contact introuvable"),
            @ApiResponse(responseCode = "409", description = "Contact desactive ou e-mail deja utilise")
    })
    public ContactResponse update(@PathVariable("id") Long id,
                                  @Valid @RequestBody ContactUpdateRequest request) {
        return contactService.update(id, request);
    }

    @PatchMapping("/{id}/deactivate")
    @Operation(summary = "Desactiver un contact",
            description = "Desactivation logique (aucune suppression). Revoque toutes ses permissions accordees "
                    + "(historique performedBy = SYSTEM). Repeter l'operation ne produit aucune erreur.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Contact desactive"),
            @ApiResponse(responseCode = "403", description = "Role different de RETIREE"),
            @ApiResponse(responseCode = "404", description = "Contact introuvable")
    })
    public ContactResponse deactivate(@PathVariable("id") Long id) {
        return contactService.deactivate(id);
    }
}