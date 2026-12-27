package tn.esprit.ms5.event;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import tn.esprit.ms5.entity.enums.DataCategory;
import tn.esprit.ms5.repository.ProcessedEventRepository;
import tn.esprit.ms5.service.CaregiverAlertService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** A2 : alerte de mobilite publiee par MS2. Consentement requis : PHYSICAL_ACTIVITY. */
@Component
@ConditionalOnProperty(name = "wellnest.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class MobilityAlertListener {

    public static final String TOPIC = "wellnest.activity.mobility-alert-raised";

    private static final Logger log = LoggerFactory.getLogger(MobilityAlertListener.class);
    private static final int ID_MAX_LENGTH = 100;

    private final JsonMapper jsonMapper;
    private final CaregiverAlertService caregiverAlertService;
    private final ProcessedEventRepository processedEventRepository;

    public MobilityAlertListener(JsonMapper jsonMapper,
                                 CaregiverAlertService caregiverAlertService,
                                 ProcessedEventRepository processedEventRepository) {
        this.jsonMapper = jsonMapper;
        this.caregiverAlertService = caregiverAlertService;
        this.processedEventRepository = processedEventRepository;
    }

    @KafkaListener(topics = TOPIC, groupId = "${spring.kafka.consumer.group-id:caregiver-social}")
    public void onMessage(String json) {
        MobilityAlertRaisedEvent event;
        try {
            event = jsonMapper.readValue(json, MobilityAlertRaisedEvent.class);
        } catch (JacksonException e) {
            log.warn("A2 ignore : message illisible ({})", e.getOriginalMessage());
            return;
        }
        if (event == null || !isValidId(event.eventId()) || !isValidId(event.userId())) {
            log.warn("A2 ignore : eventId ou userId absent ou trop long");
            return;
        }
        Optional<String> message = describe(event);
        if (message.isEmpty()) {
            log.warn("A2 ignore : alertType inconnu ({}), evenement {}", event.alertType(), event.eventId());
            return;
        }
        try {
            CaregiverAlertService.Outcome outcome = caregiverAlertService.recordAlert(
                    event.eventId(), TOPIC, DataCategory.PHYSICAL_ACTIVITY, event.userId(), message.get());
            if (outcome.duplicate()) {
                log.info("A2 : evenement {} deja traite", event.eventId());
            } else {
                log.info("A2 : evenement {}, {} alerte(s) enregistree(s)", event.eventId(), outcome.recorded());
            }
        } catch (DataIntegrityViolationException e) {
            // Deux traitements simultanes : la transaction perdante a ete entierement annulee.
            if (!processedEventRepository.existsById(event.eventId())) {
                throw e; // une autre erreur d'integrite : Kafka reessaiera
            }
            log.info("A2 : evenement {} traite en parallele", event.eventId());
        }
    }

    private static boolean isValidId(String value) {
        return StringUtils.hasText(value) && value.length() <= ID_MAX_LENGTH;
    }

    private static Optional<String> describe(MobilityAlertRaisedEvent event) {
        if (event.alertType() == null) {
            return Optional.empty();
        }
        String percent = event.deviationPercent() == null ? "" : " de " + Math.round(Math.abs(event.deviationPercent())) + " %";
        return switch (event.alertType()) {
            case "STEP_DROP" -> Optional.of("Baisse du nombre de pas" + percent + " : prendre des nouvelles");
            case "SEDENTARY_INCREASE" -> Optional.of("Temps sédentaire en hausse" + percent + " : prendre des nouvelles");
            case "ACTIVITY_DROP" -> Optional.of("Baisse de l'activité physique" + percent + " : prendre des nouvelles");
            default -> Optional.empty();
        };
    }
}
