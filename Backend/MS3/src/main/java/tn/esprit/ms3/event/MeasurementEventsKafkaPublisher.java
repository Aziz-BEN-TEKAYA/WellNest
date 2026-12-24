package tn.esprit.ms3.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class MeasurementEventsKafkaPublisher {

    public static final String TOPIC = "wellnest.health.measurement-to-watch";

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;

    @TransactionalEventListener                      // envoye seulement si la transaction est validee
    public void on(MeasurementToWatchEvent event) {
        try {
            kafkaTemplate.send(TOPIC, event.userId(), jsonMapper.writeValueAsString(event))
                    .whenComplete((result, error) -> {
                        if (error != null) log.warn("Evenement non publie : {}", error.getMessage());
                        else log.info("Evenement publie sur {} (mesure {})", TOPIC, event.measurementId());
                    });
        } catch (Exception e) {
            log.warn("Evenement non publie : {}", e.getMessage());   // Kafka arrete : on ne bloque pas la requete
        }
    }
}