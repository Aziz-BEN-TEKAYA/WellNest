package tn.esprit.ms1.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.esprit.ms1.service.HydratationService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Communication ASYNCHRONE entrante : ecoute les seances terminees publiees par Physical Activity (MS2)
 * et adapte l'hydratation a l'effort. Si MS1 est arrete, les messages attendent dans Kafka.
 */
@Component
@ConditionalOnProperty(name = "wellnest.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class ActivityEventsKafkaListener {

    private static final Logger log = LoggerFactory.getLogger(ActivityEventsKafkaListener.class);

    private final JsonMapper jsonMapper;
    private final HydratationService hydratation;

    public ActivityEventsKafkaListener(JsonMapper jsonMapper, HydratationService hydratation) {
        this.jsonMapper = jsonMapper;
        this.hydratation = hydratation;
    }

    @KafkaListener(topics = KafkaTopics.ACTIVITY_SESSION_COMPLETED, groupId = KafkaTopics.CONSUMER_GROUP)
    public void onSessionCompleted(String json) {
        ActivitySessionCompletedEvent event;
        try {
            event = jsonMapper.readValue(json, ActivitySessionCompletedEvent.class);
        } catch (JacksonException e) {
            // Message illisible : on le journalise et on passe au suivant (sinon il bloquerait la file)
            log.warn("Evenement seance illisible ignore : {}", json);
            return;
        }
        hydratation.adapterApresEffort(event);
    }
}
