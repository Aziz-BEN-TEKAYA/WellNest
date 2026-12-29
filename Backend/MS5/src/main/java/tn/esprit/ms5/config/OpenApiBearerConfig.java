package tn.esprit.ms5.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Documentation Swagger de MS5 hors profil dev (Docker, Gateway) : bouton "Authorize" pour coller
 * le jeton Keycloak, comme pour les autres microservices. En profil dev, OpenApiConfig declare
 * a la place les en-tetes de simulation.
 */
@Configuration
@Profile("!dev")
public class OpenApiBearerConfig {

    @Bean
    public OpenAPI ms5OpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("WellNest MS5 - Caregiver & Social Connection")
                        .version("0.0.1")
                        .description("Cliquez sur Authorize et collez le jeton Keycloak (access_token), sans le mot Bearer."))
                .components(new Components().addSecuritySchemes("bearer", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}
