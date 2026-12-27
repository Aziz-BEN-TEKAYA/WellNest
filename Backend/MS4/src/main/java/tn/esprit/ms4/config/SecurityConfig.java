package tn.esprit.ms4.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import tn.esprit.ms4.controller.ApiConstants;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * MS4 est un OAuth2 Resource Server (realm Keycloak "wellnest"), meme modele que MS1, MS2, MS3 et MS6.
 *
 * - Token obligatoire (401 sinon), sauf Swagger et /actuator/health|info.
 * - Roles du realm (realm_access.roles) -> ROLE_RETIREE, ROLE_CAREGIVER, ROLE_SPECIALIST, ROLE_ADMIN.
 * - L'en-tete X-User-Id designe le senior concerne : un senior ne peut y mettre que son propre
 *   identifiant ("sub" du token) ; aidant, specialiste et admin peuvent agir pour un senior (UserAccessInterceptor).
 * - Export pour l'AI Engine (/export) : compte technique AI_ENGINE ou ADMIN ; AI_ENGINE n'a acces a rien d'autre.
 *
 * wellnest.security.enabled=false (par defaut, developpement) : tout est ouvert,
 * l'utilisateur est identifie par l'en-tete X-User-Id seul.
 */
@Configuration
public class SecurityConfig {

    static final List<String> WELLNEST_ROLES = List.of(Roles.RETIREE, Roles.CAREGIVER, Roles.SPECIALIST, Roles.ADMIN);

    private static final String[] PUBLIC_PATHS = {
            "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/actuator/health/**", "/actuator/info", "/error"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   @Value("${wellnest.security.enabled:false}") boolean securityEnabled) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!securityEnabled) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }
        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .requestMatchers("/actuator/**").hasRole(Roles.ADMIN)
                        .requestMatchers(ApiConstants.BASE_PATH + "/export/**").hasAnyRole(Roles.AI_ENGINE, Roles.ADMIN)
                        .anyRequest().hasAnyRole(WELLNEST_ROLES.toArray(String[]::new)))
                .oauth2ResourceServer(o -> o.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::realmRoles);
        return converter;
    }

    /** realm_access.roles du token Keycloak -> ROLE_xxx (roles techniques de Keycloak ignores). */
    static Collection<GrantedAuthority> realmRoles(Jwt jwt) {
        Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
        if (realm == null || !(realm.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .map(String::valueOf)
                .filter(r -> WELLNEST_ROLES.contains(r) || Roles.AI_ENGINE.equals(r))
                .<GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r))
                .toList();
    }
}
