package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.Interaction;
import tn.esprit.ms5.entity.ProcessedEvent;
import tn.esprit.ms5.entity.Visit;
import tn.esprit.ms5.entity.enums.DataCategory;
import tn.esprit.ms5.entity.enums.DataSource;
import tn.esprit.ms5.entity.enums.InteractionType;
import tn.esprit.ms5.repository.InteractionRepository;
import tn.esprit.ms5.repository.ProcessedEventRepository;
import tn.esprit.ms5.repository.SharingPermissionRepository;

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

    private final SharingPermissionRepository permissionRepository;
    private final InteractionRepository interactionRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final Clock clock;

    public CaregiverAlertService(SharingPermissionRepository permissionRepository,
                                 InteractionRepository interactionRepository,
                                 ProcessedEventRepository processedEventRepository,
                                 Clock clock) {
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
        if (processedEventRepository.existsById(eventId)) {
            return new Outcome(true, 0);
        }
        Instant now = Instant.now(clock);
        // flush immediat : un doublon simultane echoue ici, avant de creer la moindre alerte
        processedEventRepository.saveAndFlush(new ProcessedEvent(eventId, topic, now));

        List<Contact> caregivers = permissionRepository.findAuthorizedCaregivers(seniorId, category);
        for (Contact caregiver : caregivers) {
            interactionRepository.save(new Interaction(seniorId, caregiver, (Visit) null,
                    InteractionType.PHONE_CALL, LocalDateTime.now(clock), null, message,
                    DataSource.ALERT, now));
        }
        return new Outcome(false, caregivers.size());
    }
}
