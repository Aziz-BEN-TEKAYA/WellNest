package tn.esprit.apigateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.Buildable;
import org.springframework.cloud.gateway.route.builder.PredicateSpec;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;

/**
 * Point d'entree unique de WellNest (port 8888) : chaque requete est transmise au bon
 * microservice, trouve dynamiquement dans Eureka (uri lb://NOM = spring.application.name).
 * <p>
 * Toutes les routes sont declarees ici, en Java (Atelier 6, partie 3, methode 1).
 * Les reglages (port, Eureka, Swagger, logs, circuit breaker) restent dans application.properties.
 * {@code @EnableDiscoveryClient} est facultative depuis Spring Cloud Edgware (la dependance
 * eureka-client suffit) ; elle est gardee pour rendre l'intention visible.
 */
@SpringBootApplication
@EnableDiscoveryClient
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }

    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                // --- API : un prefixe d'URL -> un microservice ---
                .route("nutrition", r -> r.path("/api/nutrition/**")
                        .uri("lb://MS1"))
                // MS2 protege par un circuit breaker : si le service est indisponible, la Gateway
                // repond avec /fallback/activity (FallbackController) au lieu d'une erreur.
                .route("physical-activity", r -> r.path("/api/v1/activity/**")
                        .filters(f -> f.circuitBreaker(cb -> cb
                                .setName("physicalActivityCB")
                                .setFallbackUri("forward:/fallback/activity")))
                        .uri("lb://MS2"))
                .route("health-profile", r -> r.path("/api/health/**")
                        .uri("lb://MS3"))
                .route("sleep-wellness", r -> r.path("/api/v1/sleep-wellness/**")
                        .uri("lb://MS4"))
                .route("caregiver-social", r -> r.path("/api/activities/**", "/api/contacts/**",
                                "/api/interactions/**", "/api/participations/**", "/api/reviews/**",
                                "/api/visits/**", "/api/participation-analyses/**", "/api/ms5/**")
                        .uri("lb://MS5"))
                .route("store", r -> r.path("/api/v1/store/**")
                        .uri("lb://MS6"))
                // MS7 est en Python (FastAPI) : il s'enregistre lui-meme dans Eureka sous le nom MS7
                .route("ai-engine", r -> r.path("/api/v1/ai/**")
                        .uri("lb://MS7"))

                // --- Documentation (Swagger unifie) ---
                // Chaque microservice publie sa doc sur /v3/api-docs (a la racine, hors de son prefixe d'API) :
                // /docs/msX/v3/api-docs est reecrit en /v3/api-docs avant d'etre transmis.
                .route("docs-nutrition", r -> docs(r, "ms1", "MS1"))
                .route("docs-physical-activity", r -> docs(r, "ms2", "MS2"))
                .route("docs-health-profile", r -> docs(r, "ms3", "MS3"))
                .route("docs-sleep-wellness", r -> docs(r, "ms4", "MS4"))
                .route("docs-caregiver-social", r -> docs(r, "ms5", "MS5"))
                .route("docs-store", r -> docs(r, "ms6", "MS6"))
                .route("docs-ai-engine", r -> docs(r, "ms7", "MS7"))
                .build();
    }

    /** Route de documentation : /docs/{prefix}/... -> /... sur le microservice {service}. */
    private static Buildable<Route> docs(PredicateSpec r, String prefix, String service) {
        return r.path("/docs/" + prefix + "/**")
                .filters(f -> f.rewritePath("/docs/" + prefix + "/(?<segment>.*)", "/${segment}"))
                .uri("lb://" + service);
    }
}
