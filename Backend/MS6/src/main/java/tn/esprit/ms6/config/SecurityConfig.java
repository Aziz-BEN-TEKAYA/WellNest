package tn.esprit.ms6.config;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Sécurité MS6 (Keycloak, realm wellnest).
 * Interrupteur : wellnest.security.enabled (false = tout ouvert, pour le développement).
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final List<String> WELLNEST_ROLES =
            List.of("RETIREE", "CAREGIVER", "SPECIALIST", "ADMIN");

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   @Value("${wellnest.security.enabled:true}") boolean enabled) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!enabled) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }

        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
                                "/actuator/health/**", "/actuator/info", "/actuator/circuitbreakers/**").permitAll()
                        // Catalogue : écritures réservées à l'administrateur
                        .requestMatchers(HttpMethod.POST, "/api/v1/store/products/**", "/api/v1/store/categories/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/store/products/**", "/api/v1/store/categories/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/store/products/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/store/products/**", "/api/v1/store/categories/**").hasRole("ADMIN")
                        // Faire avancer la livraison : administrateur
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/store/orders/*/status").hasRole("ADMIN")
                        // Espace administrateur (statistiques) : ADMIN seulement
                        .requestMatchers("/api/v1/store/admin/**").hasRole("ADMIN")
                        // Le reste (lectures, paniers, commandes, paiement) : utilisateur connecté
                        // Export pour l'IA : compte technique ou administrateur
                        .requestMatchers("/api/v1/store/export/**").hasAnyRole("AI_ENGINE", "ADMIN")
                        // Le reste : une personne connectée (pas le compte technique)
                        .anyRequest().hasAnyRole(WELLNEST_ROLES.toArray(String[]::new)))
                .oauth2ResourceServer(o -> o.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));

        return http.build();
    }

    /** realm_access.roles -> ROLE_RETIREE, ROLE_ADMIN... (utilisable avec hasRole) */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
            if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
                return List.of();
            }
            return roles.stream()
                    .map(String::valueOf)
                    .filter(r -> WELLNEST_ROLES.contains(r) || "AI_ENGINE".equals(r))
                    .<GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r))
                    .toList();
        });
        return converter;
    }
}