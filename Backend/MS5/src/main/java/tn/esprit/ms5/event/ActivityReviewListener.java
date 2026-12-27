package tn.esprit.ms5.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import tn.esprit.ms5.repository.ProcessedEventRepository;
import tn.esprit.ms5.service.ActivityHubService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** A6 : avis d'activite (aucune alerte, donc aucun consentement a verifier). */
@Component
@ConditionalOnProperty(name = "wellnest.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class ActivityReviewListener {

    public static final String TOPIC = "wellnest.activity.session-reviewed";

    private static final Logger log = LoggerFactory.getLogger(ActivityReviewListener.class);

    private final JsonMapper jsonMapper;
    private final ActivityHubService hubService;
    private final ProcessedEventRepository processedEventRepository;

    public ActivityReviewListener(JsonMapper jsonMapper, ActivityHubService hubService,
                                  ProcessedEventRepository processedEventRepository) {
        this.jsonMapper = jsonMapper;
        this.hubService = hubService;
        this.processedEventRepository = processedEventRepository;
    }

    @KafkaListener(topics = TOPIC, groupId = "${spring.kafka.consumer.group-id:caregiver-social}")
    public void onMessage(String json) {
        SessionReviewedEvent e;
        try {
            e = jsonMapper.readValue(json, SessionReviewedEvent.class);
        } catch (JacksonException ex) {
            log.warn("A6 ignore : message illisible ({})", ex.getOriginalMessage());
            return;
        }
        if (e == null || !shortText(e.eventId(), 100) || !shortText(e.userId(), 100)
                || e.sessionId() == null || e.activityTypeId() == null || !shortText(e.activityType(), 200)
                || e.rating() == null || e.rating() < 1 || e.rating() > 5) {
            log.warn("A6 ignore : champ obligatoire absent ou invalide");
            return;
        }
        try {
            boolean saved = hubService.saveReview(e.eventId(), TOPIC, e.occurredAt(), e.userId(), e.sessionId(),
                    e.activityTypeId(), e.activityType(), cut(e.category(), 200), cut(e.intensity(), 40),
                    e.rating(), cut(e.comment(), 1000), Boolean.TRUE.equals(e.recommended()));
            log.info("A6 : evenement {} {}", e.eventId(), saved ? "enregistre" : "deja traite");
        } catch (DataIntegrityViolationException ex) {
            if (!processedEventRepository.existsById(e.eventId())) {
                throw ex;
            }
            log.info("A6 : evenement {} traite en parallele", e.eventId());
        }
    }

    private static boolean shortText(String value, int max) {
        return StringUtils.hasText(value) && value.length() <= max;
    }

    private static String cut(String value, int max) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
