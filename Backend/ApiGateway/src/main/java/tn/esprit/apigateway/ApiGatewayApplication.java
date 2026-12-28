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
                // --- API : un prefixe d'URL -> un microservice, chacun protege par son circuit breaker ---
                // Si le service est arrete, trop lent ou absent d'Eureka, la Gateway repond tout de suite
                // avec /fallback/{service} (FallbackController) au lieu d'une erreur technique.
                .route("nutrition", r -> api(r, "nutrition", "MS1", "/api/nutrition/**"))
                .route("physical-activity", r -> api(r, "physical-activity", "MS2", "/api/v1/activity/**"))
                .route("health-profile", r -> api(r, "health-profile", "MS3", "/api/health/**"))
                .route("sleep-wellness", r -> api(r, "sleep-wellness", "MS4", "/api/v1/sleep-wellness/**"))
                .route("caregiver-social", r -> api(r, "caregiver-social", "MS5",
                        "/api/activities/**", "/api/contacts/**", "/api/interactions/**", "/api/participations/**",
                        "/api/reviews/**", "/api/visits/**", "/api/participation-analyses/**", "/api/ms5/**"))
                .route("store", r -> api(r, "store", "MS6", "/api/v1/store/**"))
                // MS7 est en Python (FastAPI) : il s'enregistre lui-meme dans Eureka sous le nom MS7
                .route("ai-engine", r -> api(r, "ai-engine", "MS7", "/api/v1/ai/**"))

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

    /**
     * Route d'API : chemins -> microservice {service}, avec un circuit breaker nomme {name}CB
     * (reglages : resilience4j.* dans application.properties) et la reponse de repli /fallback/{name}.
     */
    private static Buildable<Route> api(PredicateSpec r, String name, String service, String... paths) {
        return r.path(paths)
                .filters(f -> f.circuitBreaker(cb -> cb
                        .setName(name + "CB")
                        .setFallbackUri("forward:/fallback/" + name)))
                .uri("lb://" + service);
    }

    /** Route de documentation : /docs/{prefix}/... -> /... sur le microservice {service}. */
    private static Buildable<Route> docs(PredicateSpec r, String prefix, String service) {
        return r.path("/docs/" + prefix + "/**")
                .filters(f -> f.rewritePath("/docs/" + prefix + "/(?<segment>.*)", "/${segment}"))
                .uri("lb://" + service);
    }
}
