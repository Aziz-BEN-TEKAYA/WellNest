package tn.esprit.apigateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Atelier 6, bonus : reponse de repli du circuit breaker.
 * Quand Physical Activity (MS2) est indisponible, la Gateway renvoie ce message clair
 * au lieu de laisser le client attendre ou recevoir une erreur technique.
 */
@RestController
public class FallbackController {

    @RequestMapping("/fallback/activity")
    public Mono<ResponseEntity<Map<String, Object>>> activityFallback() {
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "service", "physical-activity",
                "message", "Le service Activite physique est temporairement indisponible. Reessayez dans quelques instants.",
                "degraded", true,
                "timestamp", LocalDateTime.now().toString())));
    }
}
