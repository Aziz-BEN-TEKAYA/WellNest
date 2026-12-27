package tn.esprit.ms4.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * Communication ASYNCHRONE sortante : envoie les nuits difficiles dans Kafka.
 *
 * - @TransactionalEventListener : envoi seulement APRES le commit, jamais pour une nuit non enregistree.
 * - Kafka arrete : la nuit reste enregistree, la requete HTTP reussit et l'echec est journalise.
 * - Desactivable avec wellnest.kafka.enabled=false (tests, poste sans Kafka).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "wellnest.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class SleepEventsKafkaPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;

    @TransactionalEventListener
    public void on(PoorNightDetectedEvent event) {
        String topic = KafkaTopics.SLEEP_POOR_NIGHT_DETECTED;
        try {
            // Cle = userId : les evenements d'un meme senior restent dans l'ordre (meme partition)
            kafkaTemplate.send(topic, event.userId(), jsonMapper.writeValueAsString(event))
                    .whenComplete((result, error) -> {
                        if (error != null) {
                            log.warn("Evenement NON publie dans {} : {}", topic, error.getMessage());
                        } else {
                            log.info("Evenement publie dans {} (nuit {})", topic, event.sleepRecordId());
                        }
                    });
        } catch (Exception e) {
            // Kafka injoignable au moment de l'envoi : on n'empeche pas la reponse HTTP
            log.warn("Evenement NON publie dans {} : {}", topic, e.getMessage());
        }
    }
}
