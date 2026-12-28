package tn.esprit.ms4.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    /** Bouton « Authorize » de Swagger : coller le jeton Keycloak (Bearer) pour tester les endpoints. */
    @Bean
    public OpenAPI ms4OpenApi() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("bearer", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"))
                .info(new Info()
                        .title("WellNest MS4 - Sleep & Mental Wellness")
                        .version("v1")
                        .description("Suivi du sommeil, de l'humeur, du stress et des activites de detente. "
                                + "Toutes les donnees sont saisies manuellement par le retraite (pas de montre connectee). "
                                + "Appels avec le jeton Keycloak (bouton Authorize) ; l'en-tete X-User-Id designe le retraite concerne."));
    }
}
