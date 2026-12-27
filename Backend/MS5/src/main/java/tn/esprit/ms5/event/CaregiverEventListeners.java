package tn.esprit.ms5.event;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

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

/** A1, A3, A4 et rapport du jour. A2 reste dans MobilityAlertListener. */
@Component
@ConditionalOnProperty(name = "wellnest.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class CaregiverEventListeners {

    public static final String MEASUREMENT_TOPIC = "wellnest.health.measurement-to-watch";
    public static final String POOR_NIGHT_TOPIC = "wellnest.sleep.poor-night-detected";
    public static final String ORDER_TOPIC = "wellnest.store.order-placed";
    public static final String REPORT_TOPIC = "wellnest.ai.daily-report-ready";

    private static final String GROUP = "${spring.kafka.consumer.group-id:caregiver-social}";
    private static final Logger log = LoggerFactory.getLogger(CaregiverEventListeners.class);

    private final JsonMapper jsonMapper;
    private final CaregiverAlertService alertService;
    private final ProcessedEventRepository processedEventRepository;

    public CaregiverEventListeners(JsonMapper jsonMapper,
                                   CaregiverAlertService alertService,
                                   ProcessedEventRepository processedEventRepository) {
        this.jsonMapper = jsonMapper;
        this.alertService = alertService;
        this.processedEventRepository = processedEventRepository;
    }

    @KafkaListener(topics = MEASUREMENT_TOPIC, groupId = GROUP)
    public void onMeasurementToWatch(String json) {
        MeasurementToWatchEvent event = read(json, MeasurementToWatchEvent.class, "A1");
        if (event == null || !valid("A1", event.eventId(), event.userId())) {
            return;
        }
        if (!StringUtils.hasText(event.name())) {
            log.warn("A1 ignore : nom de la mesure absent");
            return;
        }
        String detail = event.value() == null ? ""
                : " (" + BigDecimal.valueOf(event.value()).stripTrailingZeros().toPlainString()
                + (event.unit() == null ? "" : " " + event.unit()) + ")";
        String message = event.name() + " à surveiller" + detail + " : prendre des nouvelles";
        process("A1", event.eventId(), () -> alertService.recordAlert(event.eventId(), MEASUREMENT_TOPIC,
                DataCategory.HEALTH_PROFILE, event.userId(), limit(message)));
    }

    @KafkaListener(topics = POOR_NIGHT_TOPIC, groupId = GROUP)
    public void onPoorNight(String json) {
        PoorNightDetectedEvent event = read(json, PoorNightDetectedEvent.class, "A3");
        if (event == null || !valid("A3", event.eventId(), event.userId())) {
            return;
        }
        if (event.sleepRecordId() == null || event.sleepDate() == null) {
            log.warn("A3 ignore : sleepRecordId ou sleepDate absent");
            return;
        }
        process("A3", event.eventId(), () -> alertService.recordPoorNight(event.eventId(), POOR_NIGHT_TOPIC,
                event.userId(), event.sleepRecordId(), event.sleepDate()));
    }

    @KafkaListener(topics = ORDER_TOPIC, groupId = GROUP)
    public void onOrderPlaced(String json) {
        OrderPlacedEvent event = read(json, OrderPlacedEvent.class, "A4");
        if (event == null || !valid("A4", event.eventId(), event.userId())) {
            return;
        }
        List<String> toInstall = event.items() == null ? List.of() : event.items().stream()
                .filter(Objects::nonNull)
                .filter(OrderPlacedEvent.Item::installationRequired)
                .map(item -> StringUtils.hasText(item.name()) ? item.name() : "équipement")
                .toList();
        if (toInstall.isEmpty()) {
            return;
        }
        process("A4", event.eventId(), () -> alertService.recordInstallationVisits(event.eventId(), ORDER_TOPIC,
                event.userId(), event.orderId(), toInstall));
    }

    @KafkaListener(topics = REPORT_TOPIC, groupId = GROUP)
    public void onDailyReport(String json) {
        DailyReportReadyEvent event = read(json, DailyReportReadyEvent.class, "Rapport");
        if (event == null || !valid("Rapport", event.eventId(), event.userId())
                || event.pointsToWatch() == null || event.pointsToWatch() <= 0) {
            return;
        }
        int points = event.pointsToWatch();
        String message = "Rapport du jour : " + points + (points == 1 ? " point" : " points") + " à surveiller";
        process("Rapport", event.eventId(), () -> alertService.recordAlert(event.eventId(), REPORT_TOPIC,
                DataCategory.HEALTH_PROFILE, event.userId(), message));
    }

    private <T> T read(String json, Class<T> type, String label) {
        try {
            return jsonMapper.readValue(json, type);
        } catch (JacksonException e) {
            log.warn("{} ignore : message illisible ({})", label, e.getOriginalMessage());
            return null;
        }
    }

    private static boolean valid(String label, String eventId, String userId) {
        boolean valid = StringUtils.hasText(eventId) && eventId.length() <= 100
                && StringUtils.hasText(userId) && userId.length() <= 100;
        if (!valid) {
            log.warn("{} ignore : eventId ou userId absent ou trop long", label);
        }
        return valid;
    }

    /** La colonne notes accepte 500 caracteres. */
    private static String limit(String message) {
        return message.length() > 500 ? message.substring(0, 500) : message;
    }

    private void process(String label, String eventId, Supplier<CaregiverAlertService.Outcome> action) {
        try {
            CaregiverAlertService.Outcome outcome = action.get();
            if (outcome.duplicate()) {
                log.info("{} : evenement {} deja traite", label, eventId);
            } else {
                log.info("{} : evenement {}, {} element(s) enregistre(s)", label, eventId, outcome.recorded());
            }
        } catch (DataIntegrityViolationException e) {
            if (!processedEventRepository.existsById(eventId)) {
                throw e;
            }
            log.info("{} : evenement {} traite en parallele", label, eventId);
        }
    }
}
