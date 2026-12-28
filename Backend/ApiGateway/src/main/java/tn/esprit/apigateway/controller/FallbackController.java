package tn.esprit.apigateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Reponse de repli des circuit breakers (un par microservice, voir ApiGatewayApplication).
 * Quand un service est indisponible, la Gateway renvoie tout de suite ce message clair (503)
 * au lieu de laisser le client attendre ou recevoir une erreur technique.
 */
@RestController
public class FallbackController {

    /** Nom de route -> nom du service tel que l'utilisateur le connait. */
    static final Map<String, String> SERVICES = Map.of(
            "nutrition", "Repas et eau",
            "physical-activity", "Activité physique",
            "health-profile", "Profil de santé",
            "sleep-wellness", "Sommeil et humeur",
            "caregiver-social", "Proches et sorties",
            "store", "Boutique",
            "ai-engine", "Rapport du jour (IA)");

    @RequestMapping("/fallback/{service}")
    public Mono<ResponseEntity<Map<String, Object>>> fallback(@PathVariable String service) {
        String label = SERVICES.get(service);
        String name = label == null ? "Ce service" : "Le service « " + label + " »";
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "service", service,
                "message", name + " est temporairement indisponible. Réessayez dans quelques instants.",
                "degraded", true,
                "timestamp", LocalDateTime.now().toString())));
    }
}
