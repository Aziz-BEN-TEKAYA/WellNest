package tn.esprit.ms1.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Set;

/** Regle d'acces aux donnees : un senior ne voit et ne modifie que les siennes. */
@Component
public class CurrentUser {

    private static final Set<String> SUPPORT = Set.of("ROLE_CAREGIVER", "ROLE_SPECIALIST", "ROLE_ADMIN");

    private final boolean enabled;

    public CurrentUser(@Value("${wellnest.security.enabled:false}") boolean enabled) {
        this.enabled = enabled;
    }

    /** 403 sauf si userId est le "sub" du token, ou si l'appelant est aidant, specialiste ou admin. */
    public void requireAccessTo(String userId) {
        if (!enabled) {
            return;
        }
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt
                && (jwt.getToken().getSubject().equals(userId)
                || jwt.getAuthorities().stream().anyMatch(a -> SUPPORT.contains(a.getAuthority())))) {
            return;
        }
        throw new AccessDeniedException("Vous ne pouvez acceder qu'a vos propres donnees");
    }
}
