package tn.esprit.ms5.controller;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.config.security.CurrentUserProvider;

/**
 * PROFIL DEV UNIQUEMENT : deux routes qui n'existent que pour verifier, avec Postman, que la
 * simulation des roles fonctionne. Les regles d'acces sont dans DevSecurityConfig :
 *   /retiree-area -> role RETIREE seulement ; /admin-area -> role ADMIN seulement.
 * A supprimer quand les vraies fonctionnalites protegees par role existeront.
 */
@RestController
@RequestMapping("/api/ms5/dev")
@Profile("dev")
public class DevCheckController {

    public record AreaResponse(String area, CurrentUser user) {
    }

    private final CurrentUserProvider currentUserProvider;

    public DevCheckController(CurrentUserProvider currentUserProvider) {
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping("/retiree-area")
    public AreaResponse retireeArea() {
        return new AreaResponse("retiree", currentUserProvider.requireCurrentUser());
    }

    @GetMapping("/admin-area")
    public AreaResponse adminArea() {
        return new AreaResponse("admin", currentUserProvider.requireCurrentUser());
    }
}
