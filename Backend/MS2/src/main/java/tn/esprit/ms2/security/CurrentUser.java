package tn.esprit.ms2.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Utilisateur connecte (lu dans le JWT) et regles d'acces metier de Physical Activity.
 * Quand wellnest.security.enabled=false, aucune verification n'est faite.
 */
@Component
public class CurrentUser {

    /** Roles qui accompagnent UN senior : celui du claim followed_user_id (attribue par l'administrateur). */
    private static final Set<String> SUPPORT_ROLES = Set.of(Roles.CAREGIVER, Roles.SPECIALIST);
    static final String FOLLOWED_CLAIM = "followed_user_id";

    private final boolean enabled;

    public CurrentUser(@Value("${wellnest.security.enabled:true}") boolean enabled) {
        this.enabled = enabled;
    }

    /** sub du token Keycloak, null si personne n'est connecte (ou securite desactivee). */
    public String id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth instanceof JwtAuthenticationToken jwt ? jwt.getToken().getSubject() : null;
    }

    /** Senior suivi par l'aidant ou le specialiste connecte (claim followed_user_id), null sinon. */
    public String followedUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth instanceof JwtAuthenticationToken jwt ? jwt.getToken().getClaimAsString(FOLLOWED_CLAIM) : null;
    }

    public Set<String> roles() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return Set.of();
        }
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring(5))
                .collect(Collectors.toSet());
    }

    public boolean hasAnyRole(String... roles) {
        Set<String> mine = roles();
        return Arrays.stream(roles).anyMatch(mine::contains);
    }

    /** 403 si l'utilisateur n'a aucun des roles demandes. */
    public void requireAnyRole(String reason, String... roles) {
        if (enabled && !hasAnyRole(roles)) {
            throw new AccessDeniedException(reason);
        }
    }

    /**
     * Un senior ne peut lire ou ecrire que SES donnees (userId = sub de son token).
     * Aidant et specialiste : seulement pour le senior qu'ils suivent (claim followed_user_id).
     * Admin : pour tout senior.
     */
    public void requireAccessTo(String userId) {
        if (!enabled || userId == null) {
            return;
        }
        if (userId.equals(id()) || hasAnyRole(Roles.ADMIN)
                || (userId.equals(followedUserId()) && roles().stream().anyMatch(SUPPORT_ROLES::contains))) {
            return;
        }
        throw new AccessDeniedException("Vous ne pouvez acceder qu'a vos propres donnees");
    }
}
