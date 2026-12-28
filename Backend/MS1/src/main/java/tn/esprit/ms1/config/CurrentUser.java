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

    /** Aidant et specialiste : seulement le senior qui leur est attribue (claim followed_user_id). */
    private static final Set<String> SUPPORT = Set.of("ROLE_CAREGIVER", "ROLE_SPECIALIST");
    static final String FOLLOWED_CLAIM = "followed_user_id";

    private final boolean enabled;

    public CurrentUser(@Value("${wellnest.security.enabled:false}") boolean enabled) {
        this.enabled = enabled;
    }

    /** 403 sauf si userId est le "sub" du token, le senior suivi par l'aidant ou le specialiste, ou pour l'admin. */
    public void requireAccessTo(String userId) {
        if (!enabled) {
            return;
        }
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt
                && (jwt.getToken().getSubject().equals(userId)
                || has(jwt, "ROLE_ADMIN")
                || (userId != null && userId.equals(jwt.getToken().getClaimAsString(FOLLOWED_CLAIM))
                    && jwt.getAuthorities().stream().anyMatch(a -> SUPPORT.contains(a.getAuthority()))))) {
            return;
        }
        throw new AccessDeniedException("Vous ne pouvez acceder qu'a vos propres donnees");
    }

    private static boolean has(JwtAuthenticationToken jwt, String authority) {
        return jwt.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(authority));
    }
}
