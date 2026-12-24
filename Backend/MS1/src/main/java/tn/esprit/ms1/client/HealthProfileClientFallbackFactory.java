package tn.esprit.ms1.client;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Reponse de secours quand l'appel a Health Profile echoue.
 * - 404 : pas de profil sante -> aucune allergie connue, le repas est accepte (verified = true : MS3 a repondu).
 * - autre erreur : MS3 indisponible -> repas accepte avec un avertissement (verified = false).
 */
@Component
public class HealthProfileClientFallbackFactory implements FallbackFactory<HealthProfileClient> {

    private static final Logger log = LoggerFactory.getLogger(HealthProfileClientFallbackFactory.class);

    @Override
    public HealthProfileClient create(Throwable cause) {
        return userId -> {
            if (cause instanceof FeignException.NotFound) {
                return new UserAllergies(userId, List.of(), true);
            }
            log.warn("Health Profile indisponible pour {} : {}", userId, cause.toString());
            return new UserAllergies(userId, List.of(), false);
        };
    }
}
