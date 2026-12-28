package tn.esprit.ms5.config.security;

import java.util.List;
import java.util.Optional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * POINT D'ENTREE UNIQUE pour connaitre l'utilisateur courant.
 *
 * Les services et controleurs n'accedent jamais au JWT ni aux en-tetes dev : ils appellent
 * requireCurrentUser(). Ainsi le passage du profil dev a Keycloak ne change aucune regle metier.
 *
 * Hypothese retenue : un compte a UN SEUL role WellNest. Zero ou plusieurs roles => 403.
 */
@Component
public class CurrentUserProvider {

    public CurrentUser requireCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new AuthenticationCredentialsNotFoundException("Aucun utilisateur authentifie");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof CurrentUser currentUser) {
            return currentUser; // profil dev
        }
        if (principal instanceof Jwt jwt) {
            return fromJwt(jwt); // Keycloak
        }
        throw new AuthenticationCredentialsNotFoundException("Type d'authentification non pris en charge");
    }

    /**
     * E-mail du compte et personne retraitee suivie, lus dans le JWT Keycloak.
     * Vide en profil dev (pas de JWT) ou si l'administrateur n'a pas encore valide le compte.
     */
    public Optional<AccountLink> accountLink() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            String email = jwt.getClaimAsString("email");
            String followedUserId = jwt.getClaimAsString("followed_user_id");
            if (StringUtils.hasText(email) && StringUtils.hasText(followedUserId)) {
                return Optional.of(new AccountLink(email.trim(), followedUserId.trim()));
            }
        }
        return Optional.empty();
    }

    private CurrentUser fromJwt(Jwt jwt) {
        List<SecurityRole> roles = KeycloakRoles.extract(jwt);
        if (roles.size() != 1) {
            throw new AccessDeniedException("Le compte doit avoir exactement un role WellNest");
        }
        String name = firstText(jwt.getClaimAsString("name"),
                jwt.getClaimAsString("preferred_username"), jwt.getSubject());
        return new CurrentUser(jwt.getSubject(), name, roles.get(0));
    }

    private static String firstText(String... candidates) {
        for (String candidate : candidates) {
            if (StringUtils.hasText(candidate)) {
                return candidate;
            }
        }
        return null;
    }
}
