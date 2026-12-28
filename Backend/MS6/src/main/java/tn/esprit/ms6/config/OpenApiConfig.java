package tn.esprit.ms6.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem.HttpMethod;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI api() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("bearer", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"))
                .info(new Info().title("WellNest - Equipment Store API").version("v1"));
    }

    /** Ajoute les codes d'erreur à chaque endpoint, selon ce qu'il reçoit et qui peut l'appeler. */
    @Bean
    public OpenApiCustomizer errorResponses() {
        return openApi -> openApi.getPaths().forEach((path, item) ->
                item.readOperationsMap().forEach((method, operation) -> {
                    boolean write = method != HttpMethod.GET;
                    boolean hasBody = operation.getRequestBody() != null;
                    boolean hasParams = operation.getParameters() != null && !operation.getParameters().isEmpty();

                    add(operation, "401", "Jeton absent ou invalide");
                    if (hasBody || hasParams) {
                        add(operation, "400", "Données ou paramètres invalides");
                    }
                    if (path.contains("{") || hasBody || path.endsWith("/carts")) {
                        add(operation, "404", "Ressource introuvable");
                    }
                    if (write) {
                        add(operation, "409", "Conflit avec l'état actuel des données");
                    }
                    if (adminOnly(path, method)) {
                        add(operation, "403", "Réservé à l'administrateur");
                    }
                }));
    }

    /** Mêmes règles que dans SecurityConfig. */
    private boolean adminOnly(String path, HttpMethod method) {
        boolean catalogWrite = method != HttpMethod.GET
                && (path.startsWith("/api/v1/store/products") || path.startsWith("/api/v1/store/categories"));
        return catalogWrite
                || path.startsWith("/api/v1/store/admin")
                || path.startsWith("/api/v1/store/export")
                || path.endsWith("/status");
    }

    private void add(Operation operation, String code, String description) {
        operation.getResponses().computeIfAbsent(code, c -> new ApiResponse().description(description));
    }
}