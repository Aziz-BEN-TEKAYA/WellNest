package tn.esprit.ms2.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.esprit.ms2.service.SleepRecoveryService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Communication ASYNCHRONE entrante : ecoute les nuits difficiles publiees par Sleep & Wellness (MS4).
 * Si Physical Activity est arrete, les messages attendent dans Kafka et sont lus au redemarrage.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "wellnest.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class SleepEventsKafkaListener {

    private final JsonMapper jsonMapper;
    private final SleepRecoveryService sleepRecoveryService;

    @KafkaListener(topics = KafkaTopics.SLEEP_POOR_NIGHT_DETECTED, groupId = KafkaTopics.CONSUMER_GROUP)
    public void onPoorNight(String json) {
        PoorNightDetectedEvent event;
        try {
            event = jsonMapper.readValue(json, PoorNightDetectedEvent.class);
        } catch (JacksonException e) {
            // Message illisible : on le journalise et on passe au suivant (sinon il bloquerait la file)
            log.warn("Message sommeil illisible ignore : {}", json);
            return;
        }
        if (sleepRecoveryService.record(event)) {
            log.info("Nuit difficile recue pour {} (nuit du {}) : activites douces recommandees",
                    event.userId(), event.sleepDate());
        }
    }
}
