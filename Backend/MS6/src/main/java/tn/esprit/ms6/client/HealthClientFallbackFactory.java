package tn.esprit.ms6.client;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import feign.FeignException;
import lombok.extern.slf4j.Slf4j;

/**
 * Repli de l'appel vers MS3 : une panne de MS3 ne doit jamais faire tomber la Boutique.
 * Pas de poids connu (404) ou MS3 indisponible : on renvoie null, et le catalogue
 * affichera tous les produits avec « Verifiez la charge maximale ».
 */
@Slf4j
@Component
public class HealthClientFallbackFactory implements FallbackFactory<HealthClient> {

    @Override
    public HealthClient create(Throwable cause) {
        if (cause instanceof FeignException.NotFound) {
            log.info("MS3 : aucun poids connu pour ce senior");
        } else {
            log.warn("MS3 indisponible, mode prudent : {}", cause.getMessage());
        }
        return (userId, type) -> null;
    }
}