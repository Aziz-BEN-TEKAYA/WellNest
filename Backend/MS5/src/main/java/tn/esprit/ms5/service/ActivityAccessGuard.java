package tn.esprit.ms5.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.config.security.CurrentUserProvider;
import tn.esprit.ms5.config.security.SecurityRole;
import tn.esprit.ms5.entity.enums.UserRole;

/**
 * Garde de T3 (RetireeGuard reste reserve a T1/T2). L'utilisateur courant vient toujours de
 * CurrentUserProvider. ADMIN n'organise rien et ne consulte pas le catalogue : il ne peut
 * qu'annuler une activite (requireOrganizerOrAdmin).
 */
@Component
public class ActivityAccessGuard {

    private final CurrentUserProvider currentUserProvider;

    public ActivityAccessGuard(CurrentUserProvider currentUserProvider) {
        this.currentUserProvider = currentUserProvider;
    }

    /** Consulter catalogue, details et "mes activites" : RETIREE, CAREGIVER, SPECIALIST. */
    public CurrentUser requireCatalogReader() {
        CurrentUser user = currentUserProvider.requireCurrentUser();
        if (user.role() == SecurityRole.ADMIN) {
            throw new AccessDeniedException("Les administrateurs n'ont pas acces au catalogue des activites");
        }
        return user;
    }

    /** Creer ou modifier une activite : RETIREE, CAREGIVER, SPECIALIST. */
    public CurrentUser requireOrganizer() {
        CurrentUser user = currentUserProvider.requireCurrentUser();
        if (user.role() == SecurityRole.ADMIN) {
            throw new AccessDeniedException("Les administrateurs ne peuvent pas organiser d'activites");
        }
        return user;
    }

    /** Annuler : les trois roles metier et ADMIN sont acceptes ici ; l'appartenance est verifiee par le service. */
    public CurrentUser requireOrganizerOrAdmin() {
        CurrentUser user = currentUserProvider.requireCurrentUser();
        return switch (user.role()) {
            case RETIREE, CAREGIVER, SPECIALIST, ADMIN -> user;
            case AI_ENGINE -> throw new AccessDeniedException("Le compte technique n'a acces qu'aux exports");
        };
    }

    /** Role de securite -> role metier stocke en base. ADMIN n'a pas d'equivalent. */
    public static UserRole toUserRole(SecurityRole role) {
        return switch (role) {
            case RETIREE -> UserRole.RETIREE;
            case CAREGIVER -> UserRole.CAREGIVER;
            case SPECIALIST -> UserRole.SPECIALIST;
            case ADMIN -> throw new AccessDeniedException("Le role ADMIN ne peut pas organiser d'activites");
            case AI_ENGINE -> throw new AccessDeniedException("Le compte technique n'a acces qu'aux exports");
        };
    }
}