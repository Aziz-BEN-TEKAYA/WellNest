package tn.esprit.ms5.config.security;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Lit les roles WellNest dans un JWT Keycloak (claim standard realm_access.roles).
 * Les autres roles du token (offline_access, uma_authorization...) sont ignores.
 *
 * A CONFIRMER avec la personne qui configure le realm : noms exacts des roles et
 * emplacement du claim (realm_access ou resource_access).
 */
public final class KeycloakRoles {

    private KeycloakRoles() {
    }

    public static List<SecurityRole> extract(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null) {
            return List.of();
        }
        Object roles = realmAccess.get("roles");
        if (!(roles instanceof Collection<?> collection)) {
            return List.of();
        }
        Set<SecurityRole> found = new LinkedHashSet<>();
        for (Object item : collection) {
            if (item instanceof String text) {
                SecurityRole.from(text).ifPresent(found::add);
            }
        }
        return List.copyOf(found);
    }
}
