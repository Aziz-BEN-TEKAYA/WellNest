package tn.esprit.apigateway.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Atelier « Securisation d'une API Gateway avec Keycloak » : la Gateway est un OAuth2 Resource Server.
 * Elle refuse (401) toute requete vers un microservice sans JWT valide emis par le realm "wellnest".
 *
 * Restent publics : Eureka, Actuator, le portail Swagger unifie et les routes de documentation /docs/**,
 * le fallback du circuit breaker et les requetes CORS "preflight" (OPTIONS) du frontend.
 *
 * wellnest.security.enabled=false : tout est ouvert (developpement sans Keycloak) ; meme principe
 * que l'interrupteur de MS4.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    private static final String[] PUBLIC_PATHS = {
            "/eureka/**", "/actuator/**",
            "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/webjars/**", "/docs/**",
            "/fallback/**",
            "/api/health/emergency-pass/*"          // passeport d'urgence (QR code) : sans connexion
    };

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http,
                                                         @Value("${wellnest.security.enabled:true}") boolean enabled) {
        http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(Customizer.withDefaults());

        if (!enabled) {
            return http.authorizeExchange(exchange -> exchange.anyExchange().permitAll()).build();
        }
        return http
                .authorizeExchange(exchange -> exchange
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers(PUBLIC_PATHS).permitAll()
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
                .build();
    }

    /** CORS gere uniquement a la Gateway : le frontend Angular (4200) n'appelle que la Gateway. */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${wellnest.cors.allowed-origins:http://localhost:4200}") List<String> origins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
