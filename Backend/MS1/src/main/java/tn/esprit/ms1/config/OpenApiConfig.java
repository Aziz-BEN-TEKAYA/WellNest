package tn.esprit.ms1.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Documentation Swagger : http://localhost:8081/swagger-ui.html */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI nutritionOpenApi() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"))
                .info(new Info()
                .title("WellNest - Nutrition & Hydration API")
                .version("v1")
                .description("Repas, consommation d'eau, preferences et restrictions alimentaires, "
                        + "objectifs nutritionnels, recommandations et export pour le moteur IA (MS7)."));
    }
}
