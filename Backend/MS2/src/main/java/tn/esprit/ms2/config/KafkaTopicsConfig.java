package tn.esprit.ms2.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import tn.esprit.ms2.event.KafkaTopics;

/**
 * Creation automatique des topics au demarrage (KafkaAdmin) s'ils n'existent pas.
 * 3 partitions : plusieurs instances d'un consommateur peuvent se partager le travail.
 * 1 replique : un seul broker en developpement.
 */
@Configuration
@ConditionalOnProperty(name = "wellnest.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class KafkaTopicsConfig {

    @Bean
    NewTopic activitySessionCompletedTopic() {
        return TopicBuilder.name(KafkaTopics.ACTIVITY_SESSION_COMPLETED).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic mobilityAlertRaisedTopic() {
        return TopicBuilder.name(KafkaTopics.MOBILITY_ALERT_RAISED).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic activitySessionReviewedTopic() {
        return TopicBuilder.name(KafkaTopics.ACTIVITY_SESSION_REVIEWED).partitions(3).replicas(1).build();
    }

    /** Topic ecoute (produit par Sleep & Wellness) : cree ici aussi pour que l'ecoute demarre meme si MS4 n'a encore rien publie. */
    @Bean
    NewTopic sleepPoorNightDetectedTopic() {
        return TopicBuilder.name(KafkaTopics.SLEEP_POOR_NIGHT_DETECTED).partitions(3).replicas(1).build();
    }
}
