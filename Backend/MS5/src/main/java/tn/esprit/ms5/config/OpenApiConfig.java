package tn.esprit.ms5.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * Documentation Swagger de MS5. En profil dev uniquement : declare les en-tetes de simulation
 * d'authentification (voir DevAuthenticationFilter) pour pouvoir tester depuis Swagger UI
 * via le bouton "Authorize". Hors dev, ces en-tetes sont ignores par MS5 et ne sont pas annonces.
 */
@Configuration
@Profile("dev")
public class OpenApiConfig {

    @Bean
    public OpenAPI ms5OpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("WellNest MS5 - Caregiver & Social Connection")
                        .version("0.0.1")
                        .description("Profil dev : cliquez sur Authorize et renseignez X-Dev-User-Id et X-Dev-Role "
                                + "(RETIREE, CAREGIVER, SPECIALIST ou ADMIN). X-Dev-User-Name est facultatif "
                                + "(ASCII sans accent)."))
                .components(new Components()
                        .addSecuritySchemes("DevUserId", header("X-Dev-User-Id",
                                "Obligatoire. Identifiant simule de l'utilisateur, par exemple retiree-1."))
                        .addSecuritySchemes("DevRole", header("X-Dev-Role",
                                "Obligatoire. RETIREE, CAREGIVER, SPECIALIST ou ADMIN."))
                        .addSecuritySchemes("DevUserName", header("X-Dev-User-Name",
                                "Facultatif. Nom affiche, ASCII sans accent, par exemple Leila Test.")))
                .addSecurityItem(new SecurityRequirement()
                        .addList("DevUserId")
                        .addList("DevRole")
                        .addList("DevUserName"));
    }

    private static SecurityScheme header(String headerName, String description) {
        return new SecurityScheme()
                .type(SecurityScheme.Type.APIKEY)
                .in(SecurityScheme.In.HEADER)
                .name(headerName)
                .description(description);
    }
}