package tn.esprit.ms5.config.security;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Garde-fou : le profil dev desactive l'authentification, il doit donc etre IMPOSSIBLE de
 * l'utiliser ailleurs que sur un poste de developpement. Le demarrage echoue si :
 *   1. un profil de type production est actif en meme temps (prod, production, preprod, staging) ;
 *   2. la base de donnees n'est pas locale (localhost / 127.0.0.1 / [::1], ou H2 en memoire) ;
 *   3. le serveur n'ecoute pas explicitement sur la boucle locale (server.address).
 *
 * Les classes de dev n'existent de toute facon que sous le profil dev ; sans profil dev, MS5
 * exige un JWT Keycloak valide (voir SecurityConfig).
 */
@Component
@Profile("dev")
public class DevProfileGuard {

    private static final Logger log = LoggerFactory.getLogger(DevProfileGuard.class);

    private static final Set<String> FORBIDDEN_PROFILES = Set.of("prod", "production", "preprod", "staging");
    private static final Pattern LOCAL_DB = Pattern.compile(
            "^jdbc:postgresql://(localhost|127\\.0\\.0\\.1|\\[::1])([:/?].*)?$");
    private static final Set<String> LOOPBACK = Set.of("127.0.0.1", "localhost", "::1", "[::1]");

    public DevProfileGuard(Environment environment) {
        for (String profile : environment.getActiveProfiles()) {
            if (FORBIDDEN_PROFILES.contains(profile.toLowerCase(Locale.ROOT))) {
                throw new IllegalStateException("Le profil 'dev' (authentification simulee) ne peut pas etre "
                        + "combine avec le profil '" + profile + "'. Demarrage refuse.");
            }
        }
        String url = environment.getProperty("spring.datasource.url", "");
        if (!url.startsWith("jdbc:h2:mem:") && !LOCAL_DB.matcher(url).matches()) {
            throw new IllegalStateException("Le profil 'dev' exige une base de donnees locale. "
                    + "spring.datasource.url refusee : " + url);
        }
        String address = environment.getProperty("server.address");
        if (address == null || !LOOPBACK.contains(address.trim().toLowerCase(Locale.ROOT))) {
            throw new IllegalStateException("Le profil 'dev' exige server.address=127.0.0.1 "
                    + "(valeur actuelle : " + address + "). Verifier que "
                    + "src/main/resources/application-dev.properties existe, porte exactement ce nom "
                    + "et contient cette ligne ; puis relancer apres un 'clean'. Demarrage refuse.");
        }
        log.warn("PROFIL DEV ACTIF : authentification simulee par en-tetes X-Dev-*. "
                + "Ne jamais utiliser en dehors du poste de developpement.");
    }
}
