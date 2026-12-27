package tn.esprit.ms5.config.security;

import java.util.Arrays;
import java.util.Optional;

/**
 * Roles de SECURITE (ceux de Keycloak) : ils decident QUI peut appeler quel endpoint.
 *
 * Ne pas confondre avec l'enum metier UserRole (RETIREE, CAREGIVER, SPECIALIST) qui sera
 * stocke en base. ADMIN n'existe qu'ici : un administrateur n'organise ni ne participe a
 * rien, donc aucune colonne de MS5 n'aura jamais cette valeur.
 */
public enum SecurityRole {
    RETIREE,
    CAREGIVER,
    SPECIALIST,
    ADMIN,
    /** Compte technique de MS7 (jamais une personne) : uniquement les exports. */
    AI_ENGINE;

    /** Correspondance insensible a la casse ; vide si le texte n'est pas un role WellNest. */
    public static Optional<SecurityRole> from(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String trimmed = value.trim();
        return Arrays.stream(values())
                .filter(role -> role.name().equalsIgnoreCase(trimmed))
                .findFirst();
    }
}
