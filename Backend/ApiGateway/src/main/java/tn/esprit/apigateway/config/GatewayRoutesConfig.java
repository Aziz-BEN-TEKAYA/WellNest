package tn.esprit.apigateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Atelier 6, partie 3, methode 1 : route dynamique declaree en Java (RouteLocator).
 * <p>
 * Seule la route de Physical Activity (MS2) est ici ; les autres sont dans application.properties
 * (methode 2). Une route ne doit etre declaree qu'une fois, d'un cote ou de l'autre.
 * <p>
 * Bonus : un circuit breaker protege MS2. S'il est arrete ou en erreur, la Gateway repond
 * avec /fallback/activity (FallbackController) au lieu d'une erreur 503.
 */
@Configuration
public class GatewayRoutesConfig {

    @Bean
    public RouteLocator activityRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("physical-activity", r -> r.path("/api/v1/activity/**")
                        .filters(f -> f.circuitBreaker(cb -> cb
                                .setName("physicalActivityCB")
                                .setFallbackUri("forward:/fallback/activity")))
                        .uri("lb://MS2"))
                .build();
    }
}
