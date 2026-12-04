package tn.esprit.ms5.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.config.security.CurrentUserProvider;

/**
 * GET /api/ms5/me : renvoie l'utilisateur tel que MS5 le voit (identifiant, nom, role).
 * Utile pour verifier la securite, en profil dev comme avec Keycloak.
 */
@RestController
@RequestMapping("/api/ms5")
public class MeController {

    private final CurrentUserProvider currentUserProvider;

    public MeController(CurrentUserProvider currentUserProvider) {
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping("/me")
    public CurrentUser me() {
        return currentUserProvider.requireCurrentUser();
    }
}
