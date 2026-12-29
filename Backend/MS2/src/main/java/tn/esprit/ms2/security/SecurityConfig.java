package tn.esprit.ms2.security;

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
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Atelier « Securisation d'un microservice avec Keycloak » : MS2 est un OAuth2 Resource Server.
 *
 * - Token obligatoire (401 sinon), sauf Swagger et /actuator/health|info.
 * - Roles du realm Keycloak "wellnest" (realm_access.roles) -> autorites Spring ROLE_xxx,
 *   meme convertisseur que MS5 : RETIREE, CAREGIVER, SPECIALIST, ADMIN.
 * - Referentiels (categories, types d'activite) : modification reservee a ADMIN.
 * - Journal d'audit (/audit) : ADMIN uniquement.
 * - Export pour l'AI Engine (/export) : compte technique AI_ENGINE ou ADMIN ; AI_ENGINE n'a acces a rien d'autre.
 * - Regles plus fines (consigne professionnelle, acces aux donnees d'un autre senior) : voir CurrentUser.
 *
 * wellnest.security.enabled=false : tout est ouvert (tests, developpement sans Keycloak).
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    public static final List<String> WELLNEST_ROLES = List.of(
            Roles.RETIREE, Roles.CAREGIVER, Roles.SPECIALIST, Roles.ADMIN, Roles.AI_ENGINE);

    /** Roles d'une personne (tout sauf le compte technique). */
    private static final String[] PERSON_ROLES = {
            Roles.RETIREE, Roles.CAREGIVER, Roles.SPECIALIST, Roles.ADMIN
    };

    private static final String[] PUBLIC_PATHS = {
            "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
            "/actuator/health/**", "/actuator/info", "/actuator/circuitbreakers/**"
    };

    private static final String[] REFERENTIAL_PATHS = {
            "/api/v1/activity/categories/**", "/api/v1/activity/activity-types/**"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   @Value("${wellnest.security.enabled:true}") boolean enabled)
            throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!enabled) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }
        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .requestMatchers("/actuator/**").hasRole(Roles.ADMIN)
                        .requestMatchers("/api/v1/activity/audit/**").hasRole(Roles.ADMIN)
                        .requestMatchers("/api/v1/activity/export/**").hasAnyRole(Roles.AI_ENGINE, Roles.ADMIN)
                        .requestMatchers(HttpMethod.GET, REFERENTIAL_PATHS).hasAnyRole(PERSON_ROLES)
                        .requestMatchers(REFERENTIAL_PATHS).hasRole(Roles.ADMIN)
                        .anyRequest().hasAnyRole(PERSON_ROLES))
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    /** realm_access.roles du token Keycloak -> ROLE_RETIREE, ROLE_SPECIALIST... (roles techniques ignores). */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::realmRoles);
        return converter;
    }

    static Collection<GrantedAuthority> realmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .map(String::valueOf)
                .filter(WELLNEST_ROLES::contains)
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
