package tn.esprit.ms2.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * Envoie dans Kafka les evenements metier publies par les services.
 *
 * - AFTER_COMMIT (defaut de @TransactionalEventListener) : on n'annonce jamais une donnee
 *   qui n'a pas ete enregistree (rollback = aucun message).
 * - Envoi asynchrone : si Kafka est en panne, la requete HTTP reussit quand meme
 *   et l'echec est journalise (Kafka n'est pas indispensable au CRUD).
 * - Message = JSON texte : lisible par n'importe quel consommateur (Java, Python de l'AI Engine...).
 * - Desactivable avec wellnest.kafka.enabled=false (tests, poste sans Docker).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "wellnest.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class ActivityEventKafkaPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;

    @TransactionalEventListener
    public void on(ActivitySessionCompletedEvent event) {
        send(KafkaTopics.ACTIVITY_SESSION_COMPLETED, event.userId(), event);
    }

    @TransactionalEventListener
    public void on(MobilityAlertRaisedEvent event) {
        send(KafkaTopics.MOBILITY_ALERT_RAISED, event.userId(), event);
    }

    @TransactionalEventListener
    public void on(SessionReviewedEvent event) {
        send(KafkaTopics.ACTIVITY_SESSION_REVIEWED, event.userId(), event);
    }

    private void send(String topic, String key, Object event) {
        try {
            String json = jsonMapper.writeValueAsString(event);
            kafkaTemplate.send(topic, key, json).whenComplete((result, error) -> {
                if (error != null) {
                    log.warn("Evenement NON publie dans {} : {}", topic, error.getMessage());
                } else {
                    log.info("Evenement publie dans {} (partition {}, offset {}) : {}", topic,
                            result.getRecordMetadata().partition(), result.getRecordMetadata().offset(), json);
                }
            });
        } catch (Exception e) {
            // Kafka injoignable au moment de l'envoi : on n'empeche pas la reponse HTTP
            log.warn("Evenement NON publie dans {} : {}", topic, e.getMessage());
        }
    }
}
