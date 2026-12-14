package tn.esprit.ms2.client;

import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Reponse de secours quand l'appel a Health Profile echoue.
 * On distingue "pas de profil" (404, MS3 repond normalement) de "MS3 indisponible".
 * Dans les deux cas Physical Activity continue de fonctionner, en mode prudent.
 */
@Slf4j
@Component
public class HealthProfileClientFallbackFactory implements FallbackFactory<HealthProfileClient> {

    @Override
    public HealthProfileClient create(Throwable cause) {
        return userId -> {
            if (cause instanceof FeignException.NotFound) {
                return new HealthClearance(userId, HealthClearance.NO_PROFILE,
                        List.of("Aucun profil sante enregistre : mode prudent"));
            }
            log.warn("Health Profile indisponible pour {} : {}", userId, cause.toString());
            return new HealthClearance(userId, HealthClearance.UNAVAILABLE,
                    List.of("Profil sante momentanement indisponible : mode prudent"));
        };
    }
}
