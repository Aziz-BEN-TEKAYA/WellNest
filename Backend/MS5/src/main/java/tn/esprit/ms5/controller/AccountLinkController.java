package tn.esprit.ms5.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.ms5.dto.contact.AccountLinkResponse;
import tn.esprit.ms5.service.AccountLinkService;

/** Un proche relie son compte au contact que la personne retraitee a cree pour lui. */
@RestController
@RequestMapping("/api/contacts")
@Tag(name = "Contacts")
public class AccountLinkController {

    private final AccountLinkService accountLinkService;

    public AccountLinkController(AccountLinkService accountLinkService) {
        this.accountLinkService = accountLinkService;
    }

    @PostMapping("/link-my-account")
    @Operation(summary = "Relier mon compte au contact cree pour moi",
            description = "Pour un proche aidant ou un professionnel valide par l'administrateur : "
                    + "relie son compte au contact de la personne retraitee suivie qui porte son e-mail.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Nombre de contacts relies (0 si aucun ne porte cet e-mail)"),
            @ApiResponse(responseCode = "400", description = "Compte pas encore valide (aucune personne suivie)"),
            @ApiResponse(responseCode = "403", description = "Role different de CAREGIVER ou SPECIALIST")
    })
    public AccountLinkResponse linkMyAccount() {
        return accountLinkService.linkMyAccount();
    }
}
