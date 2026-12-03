package tn.esprit.ms6.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import tn.esprit.ms6.mapper.CategoryMapper;
import tn.esprit.ms6.repository.CategoryRepository;
import tn.esprit.ms6.repository.ProductRepository;
import tn.esprit.ms6.service.CategoryService;

/**
 * Configuration TEMPORAIRE : toutes les routes sont ouvertes pour le développement.
 * À remplacer à la séance 8 par la sécurité Keycloak (JWT et rôles).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {



    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}