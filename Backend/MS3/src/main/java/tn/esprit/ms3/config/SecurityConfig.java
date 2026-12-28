package tn.esprit.ms3.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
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
 * MS3 est un OAuth2 Resource Server (realm Keycloak "wellnest"), meme modele que MS1, MS2 et MS6.
 *
 * - Token obligatoire (401 sinon), sauf Swagger et /actuator/health|info.
 * - Roles du realm (realm_access.roles) -> ROLE_RETIREE, ROLE_CAREGIVER, ROLE_SPECIALIST, ROLE_ADMIN.
 * - Liste de tous les profils : SPECIALIST ou ADMIN (un senior ne voit pas les autres seniors).
 * - Export pour l'AI Engine (/export) : compte technique AI_ENGINE ou ADMIN.
 * - Un senior n'accede qu'a son propre profil : voir HealthAccess.
 * - MS1, MS2 et MS6 appellent MS3 en relayant le token du senior (TokenRelayInterceptor) :
 *   les regles s'appliquent donc aussi a leurs appels.
 *
 * wellnest.security.enabled=false : tout est ouvert (tests, developpement sans Keycloak).
 */
@Configuration
public class SecurityConfig {

    static final List<String> WELLNEST_ROLES = List.of(
            Roles.RETIREE, Roles.CAREGIVER, Roles.SPECIALIST, Roles.ADMIN, Roles.AI_ENGINE);

    /** Roles d'une personne (tout sauf le compte technique). */
    private static final String[] PERSON_ROLES = {Roles.RETIREE, Roles.CAREGIVER, Roles.SPECIALIST, Roles.ADMIN};

    private static final String[] PUBLIC_PATHS = {
            "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
            "/actuator/health/**", "/actuator/info", "/error",
            "/api/health/emergency-pass/*"          // passeport d'urgence : lien du QR code, sans connexion
    };

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http,
                                    @Value("${wellnest.security.enabled:false}") boolean enabled) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!enabled) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }
        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .requestMatchers("/actuator/**").hasRole(Roles.ADMIN)
                        .requestMatchers("/api/health/export/**").hasAnyRole(Roles.AI_ENGINE, Roles.ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/health/profiles").hasAnyRole(Roles.SPECIALIST, Roles.ADMIN)
                        .anyRequest().hasAnyRole(PERSON_ROLES))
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
                .filter(WELLNEST_ROLES::contains)
                .<GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r))
                .toList();
    }
}
