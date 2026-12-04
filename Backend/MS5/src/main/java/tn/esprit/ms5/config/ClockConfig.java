package tn.esprit.ms5.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Horloge unique de MS5, fixee sur le fuseau metier (Africa/Tunis).
 *
 * Convention : le code metier n'appelle JAMAIS LocalDateTime.now() ou Instant.now()
 * sans argument. Il injecte ce Clock et appelle LocalDateTime.now(clock).
 * Avantages : un seul fuseau pour toute l'application, et des tests qui peuvent
 * figer le temps (important pour "activite terminee" et la cloture automatique).
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(@Value("${ms5.time-zone:Africa/Tunis}") String timeZone) {
        return Clock.system(ZoneId.of(timeZone));
    }
}
