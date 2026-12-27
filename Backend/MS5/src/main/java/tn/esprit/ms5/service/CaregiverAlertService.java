package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.Interaction;
import tn.esprit.ms5.entity.PoorNight;
import tn.esprit.ms5.entity.ProcessedEvent;
import tn.esprit.ms5.entity.Visit;
import tn.esprit.ms5.entity.enums.DataCategory;
import tn.esprit.ms5.entity.enums.DataSource;
import tn.esprit.ms5.entity.enums.InteractionType;
import tn.esprit.ms5.repository.InteractionRepository;
import tn.esprit.ms5.repository.PoorNightRepository;
import tn.esprit.ms5.repository.ProcessedEventRepository;
import tn.esprit.ms5.repository.SharingPermissionRepository;
import tn.esprit.ms5.repository.VisitRepository;

/**
 * Point unique ou le consentement est verifie avant d'enregistrer une alerte pour un proche.
 *
 * ATTENTION : "alerte" signifie ici une Interaction de source ALERT enregistree dans MS5.
 * Aucun SMS, e-mail ou push n'est envoye a l'aidant.
 */
@Service
public class CaregiverAlertService {

    /** duplicate : evenement deja traite ; recorded : nombre d'alertes enregistrees. */
    public record Outcome(boolean duplicate, int recorded) {
    }

    private static final int POOR_NIGHTS_THRESHOLD = 3;
    private static final int PERIOD_DAYS = 7;
    private static final int INSTALLATION_DELAY_DAYS = 3;
    private static final LocalTime INSTALLATION_TIME = LocalTime.of(10, 0);
    private static final int TITLE_MAX_LENGTH = 200;

    private final VisitRepository visitRepository;
    private final PoorNightRepository poorNightRepository;
    private final SharingPermissionRepository permissionRepository;
    private final InteractionRepository interactionRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final Clock clock;

    public CaregiverAlertService(SharingPermissionRepository permissionRepository,
                                 InteractionRepository interactionRepository,
                                 ProcessedEventRepository processedEventRepository,
                                 VisitRepository visitRepository,
                                 PoorNightRepository poorNightRepository,
                                 Clock clock) {
        this.visitRepository = visitRepository;
        this.poorNightRepository = poorNightRepository;
        this.permissionRepository = permissionRepository;
        this.interactionRepository = interactionRepository;
        this.processedEventRepository = processedEventRepository;
        this.clock = clock;
    }

    /**
     * L'evenement et ses alertes sont enregistres dans la MEME transaction : tout ou rien.
     * Un evenement sans destinataire autorise est aussi marque traite, pour qu'un consentement
     * accorde plus tard ne fasse pas ressortir une ancienne alerte.
     */
    @Transactional
    public Outcome recordAlert(String eventId, String topic, DataCategory category,
                               String seniorId, String message) {
        if (!claim(eventId, topic)) {
            return new Outcome(true, 0);
        }
        return new Outcome(false, createAlerts(category, seniorId, message));
    }

    /** A4 : une visite PLANNED par article a installer, avec le premier aidant autorise (HOME_SAFETY). */
    @Transactional
    public Outcome recordInstallationVisits(String eventId, String topic, String seniorId,
                                            Long orderId, List<String> itemNames) {
        if (!claim(eventId, topic)) {
            return new Outcome(true, 0);
        }
        List<Contact> caregivers =
                permissionRepository.findAuthorizedCaregivers(seniorId, DataCategory.HOME_SAFETY);
        if (caregivers.isEmpty()) {
            return new Outcome(false, 0);
        }
        Instant now = Instant.now(clock);
        LocalDateTime start = LocalDate.now(clock).plusDays(INSTALLATION_DELAY_DAYS).atTime(INSTALLATION_TIME);
        for (String itemName : itemNames) {
            String title = "Installation : " + itemName;
            Visit visit = new Visit(caregivers.get(0),
                    title.length() > TITLE_MAX_LENGTH ? title.substring(0, TITLE_MAX_LENGTH) : title, start);
            visit.setNotes("Créée automatiquement (commande " + orderId + "). Date à confirmer.");
            visit.setCreatedAt(now);
            visit.setUpdatedAt(now);
            visitRepository.save(visit);
        }
        return new Outcome(false, itemNames.size());
    }

    /**
     * A3 : chaque nuit difficile est gardee ; une alerte (SLEEP_WELLNESS) a partir de 3 nuits
     * differentes sur 7 jours, au maximum une fois par periode de 7 jours.
     */
    @Transactional
    public Outcome recordPoorNight(String eventId, String topic, String seniorId,
                                   Long sleepRecordId, LocalDate sleepDate) {
        if (!claim(eventId, topic)) {
            return new Outcome(true, 0);
        }
        if (poorNightRepository.existsBySleepRecordId(sleepRecordId)) {
            return new Outcome(false, 0);
        }
        PoorNight night = poorNightRepository.saveAndFlush(new PoorNight(seniorId, sleepDate, sleepRecordId));
        LocalDate from = sleepDate.minusDays(PERIOD_DAYS - 1L);
        if (poorNightRepository.countNights(seniorId, from, sleepDate) < POOR_NIGHTS_THRESHOLD
                || poorNightRepository.existsByUserIdAndAlertTriggeredTrueAndSleepDateBetween(
                        seniorId, from, sleepDate)) {
            return new Outcome(false, 0);
        }
        int recorded = createAlerts(DataCategory.SLEEP_WELLNESS, seniorId,
                "Plusieurs nuits difficiles cette semaine : prendre des nouvelles");
        if (recorded > 0) {
            night.markAlertTriggered();
        }
        return new Outcome(false, recorded);
    }

    /** Reserve l'evenement. Toujours appele a l'interieur de la transaction de l'appelant. */
    private boolean claim(String eventId, String topic) {
        if (processedEventRepository.existsById(eventId)) {
            return false;
        }
        // flush immediat : un doublon simultane echoue ici, avant de creer quoi que ce soit
        processedEventRepository.saveAndFlush(new ProcessedEvent(eventId, topic, Instant.now(clock)));
        return true;
    }

    private int createAlerts(DataCategory category, String seniorId, String message) {
        Instant now = Instant.now(clock);
        List<Contact> caregivers = permissionRepository.findAuthorizedCaregivers(seniorId, category);
        for (Contact caregiver : caregivers) {
            interactionRepository.save(new Interaction(seniorId, caregiver, (Visit) null,
                    InteractionType.PHONE_CALL, LocalDateTime.now(clock), null, message,
                    DataSource.ALERT, now));
        }
        return caregivers.size();
    }
}
