package tn.esprit.ms2.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentation Swagger : http://localhost:8082/swagger-ui.html, ou via la Gateway
 * (http://localhost:8888/swagger-ui.html). Le bouton « Authorize » accepte un jeton Keycloak.
 */
@Configuration
public class OpenApiConfig {

    static final String BEARER = "bearer";

    @Bean
    public OpenAPI physicalActivityOpenApi() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Jeton d'acces Keycloak (realm wellnest)")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER))
                .info(new Info()
                        .title("WellNest - Physical Activity & Mobility API")
                        .version("v1")
                        .description("Suivi de l'activite physique et de la mobilite des retraite(e)s : "
                                + "categories, types d'activite, seances, resumes quotidiens, objectifs, "
                                + "consignes et alertes de baisse de mobilite."));
    }
}
