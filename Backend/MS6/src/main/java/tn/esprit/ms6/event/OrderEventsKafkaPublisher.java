package tn.esprit.ms6.event;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

/** Publie A4 sur Kafka, uniquement si la transaction du paiement est validée (pas de rollback). */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventsKafkaPublisher {

    public static final String TOPIC = "wellnest.store.order-placed";

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;

    @TransactionalEventListener
    public void on(OrderPlacedEvent event) {
        try {
            kafkaTemplate.send(TOPIC, event.userId(), jsonMapper.writeValueAsString(event))
                    .whenComplete((result, error) -> {
                        if (error != null) {
                            log.warn("Evenement {} non publie : {}", TOPIC, error.getMessage());
                        }
                    });
        } catch (Exception e) {
            // Kafka arrete : on ne bloque jamais le paiement
            log.warn("Evenement {} non publie : {}", TOPIC, e.getMessage());
        }
    }
}