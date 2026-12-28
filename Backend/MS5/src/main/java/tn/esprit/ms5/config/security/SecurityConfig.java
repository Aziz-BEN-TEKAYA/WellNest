package tn.esprit.ms5.config.security;

import java.util.ArrayList;
import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;

/**
 * Securite REELLE (tout profil sauf dev) : MS5 est un resource server OAuth2. Il ne gere ni login
 * ni mot de passe ; il verifie la signature du JWT emis par Keycloak et lit les roles dedans.
 *
 * Echec rapide : si aucun emetteur JWT n'est configure, l'application refuse de demarrer
 * plutot que de tourner sans protection.
 *
 * NON VALIDE contre un vrai Keycloak a ce stade : sera teste a l'integration de l'infrastructure.
 */
@Configuration
@EnableWebSecurity
@Profile("!dev")
public class SecurityConfig {

    public SecurityConfig(Environment environment) {
        boolean hasIssuer = StringUtils.hasText(
                environment.getProperty("spring.security.oauth2.resourceserver.jwt.issuer-uri"));
        boolean hasJwkSet = StringUtils.hasText(
                environment.getProperty("spring.security.oauth2.resourceserver.jwt.jwk-set-uri"));
        if (!hasIssuer && !hasJwkSet) {
            throw new IllegalStateException("Securite : hors profil 'dev', configurer "
                    + "spring.security.oauth2.resourceserver.jwt.issuer-uri (URL du realm Keycloak). "
                    + "Pour le developpement local, lancer avec le profil 'dev'.");
        }
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtAuthenticationConverter jwtAuthenticationConverter)
            throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**").permitAll()
                        // Documentation Swagger : lisible sans jeton (les appels, eux, demandent un jeton)
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/api/ms5/export/**").hasAnyRole("AI_ENGINE", "ADMIN")
                        // AI_ENGINE n'a acces a rien d'autre
                        .anyRequest().hasAnyRole("RETIREE", "CAREGIVER", "SPECIALIST", "ADMIN"))
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));
        return http.build();
    }

    /** Transforme les roles Keycloak (realm_access.roles) en autorites Spring ROLE_xxx. */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<GrantedAuthority> authorities = new ArrayList<>();
            for (SecurityRole role : KeycloakRoles.extract(jwt)) {
                authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name()));
            }
            return authorities;
        });
        return converter;
    }
}
