package tn.esprit.ms5.event;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Erreur technique (base indisponible...) : 5 nouvelles tentatives espacees de 2 secondes,
 * puis le message est journalise et abandonne pour ne pas bloquer la partition.
 */
@Configuration
@ConditionalOnProperty(name = "wellnest.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class KafkaErrorConfig {

    @Bean
    public DefaultErrorHandler kafkaErrorHandler() {
        return new DefaultErrorHandler(new FixedBackOff(2000L, 5L));
    }
}
