package tn.esprit.ms5.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.config.security.CurrentUserProvider;
import tn.esprit.ms5.config.security.SecurityRole;

/**
 * Garde commune des services de T1 : recupere l'utilisateur courant par le point d'entree
 * unique (CurrentUserProvider) et refuse tout role different de RETIREE (-> 403).
 */
@Component
public class RetireeGuard {

    private final CurrentUserProvider currentUserProvider;

    public RetireeGuard(CurrentUserProvider currentUserProvider) {
        this.currentUserProvider = currentUserProvider;
    }

    public CurrentUser requireRetiree() {
        CurrentUser user = currentUserProvider.requireCurrentUser();
        if (user.role() != SecurityRole.RETIREE) {
            throw new AccessDeniedException("Cette operation est reservee aux retraites");
        }
        return user;
    }
}