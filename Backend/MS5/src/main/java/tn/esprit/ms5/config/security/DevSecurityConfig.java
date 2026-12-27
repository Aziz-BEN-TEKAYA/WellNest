package tn.esprit.ms5.config.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Securite du profil DEV : pas de Keycloak, utilisateurs simules par en-tetes (voir
 * DevAuthenticationFilter). Sans en-tetes valides, toute route (hors sante et Swagger) renvoie 401.
 */
@Configuration
@EnableWebSecurity
@Profile("dev")
public class DevSecurityConfig {

    @Bean
    public SecurityFilterChain devSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new DevAuthenticationFilter(), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/api/ms5/dev/retiree-area").hasRole("RETIREE")
                        .requestMatchers("/api/ms5/dev/admin-area").hasRole("ADMIN")
                        .requestMatchers("/api/ms5/export/**").hasAnyRole("AI_ENGINE", "ADMIN")
                        // AI_ENGINE n'a acces a rien d'autre
                        .anyRequest().hasAnyRole("RETIREE", "CAREGIVER", "SPECIALIST", "ADMIN"))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, e) -> ApiErrorWriter.write(response, 401,
                                "Unauthorized",
                                "Authentification requise (profil dev) : envoyer " + DevAuthenticationFilter.HEADER_USER_ID
                                        + " et " + DevAuthenticationFilter.HEADER_ROLE,
                                request.getRequestURI()))
                        .accessDeniedHandler((request, response, e) -> ApiErrorWriter.write(response, 403,
                                "Forbidden", "Acces refuse pour ce role", request.getRequestURI())));
        return http.build();
    }
}
