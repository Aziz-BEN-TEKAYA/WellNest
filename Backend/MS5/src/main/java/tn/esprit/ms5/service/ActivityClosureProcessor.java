package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.ms5.entity.Activity;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.Interaction;
import tn.esprit.ms5.entity.Participation;
import tn.esprit.ms5.entity.enums.ActivityStatus;
import tn.esprit.ms5.entity.enums.DataSource;
import tn.esprit.ms5.entity.enums.InteractionType;
import tn.esprit.ms5.entity.enums.ParticipationStatus;
import tn.esprit.ms5.entity.enums.UserRole;
import tn.esprit.ms5.repository.ActivityRepository;
import tn.esprit.ms5.repository.InteractionRepository;
import tn.esprit.ms5.repository.ParticipationRepository;

/**
 * T5.1 : cloture d'UNE activite, dans UNE transaction (tout ou rien).
 * Bean distinct du planificateur : l'appel passe par le proxy Spring, donc @Transactional s'applique.
 */
@Service
public class ActivityClosureProcessor {

    private static final Logger log = LoggerFactory.getLogger(ActivityClosureProcessor.class);

    public record Outcome(boolean closed, int cancelledParticipations, int interactionsCreated) {
        static Outcome skipped() {
            return new Outcome(false, 0, 0);
        }
    }

    private final ActivityRepository activityRepository;
    private final ParticipationRepository participationRepository;
    private final InteractionRepository interactionRepository;
    private final Clock clock;

    public ActivityClosureProcessor(ActivityRepository activityRepository,
                                    ParticipationRepository participationRepository,
                                    InteractionRepository interactionRepository,
                                    Clock clock) {
        this.activityRepository = activityRepository;
        this.participationRepository = participationRepository;
        this.interactionRepository = interactionRepository;
        this.clock = clock;
    }

    @Transactional
    public Outcome close(Long activityId) {
        // Etape 1 : verrou (SELECT ... FOR UPDATE) puis reverification.
        Activity activity = activityRepository.findByIdForUpdate(activityId).orElse(null);
        LocalDateTime now = LocalDateTime.now(clock);
        if (activity == null || activity.getStatus() != ActivityStatus.SCHEDULED
                || activity.getEndDateTime().isAfter(now)) {
            return Outcome.skipped();
        }
        Instant instantNow = Instant.now(clock);
        int cancelled = 0;
        int created = 0;

        List<Participation> participations = participationRepository.findAllByActivity(activityId);
        for (Participation p : participations) {
            if (p.getStatus() == ParticipationStatus.PENDING) {
                // Etape 2
                p.setStatus(ParticipationStatus.CANCELLED);
                p.setRespondedAt(instantNow);
                cancelled++;
            } else if (p.getStatus() == ParticipationStatus.ACCEPTED) {
                // Etape 3
                if (createDerivedInteraction(activity, p, instantNow)) {
                    created++;
                }
            }
        }

        // Etape 4
        activity.setStatus(ActivityStatus.COMPLETED);
        activity.setUpdatedAt(instantNow);
        activityRepository.saveAndFlush(activity);
        log.info("Activite {} cloturee : {} participation(s) annulee(s), {} interaction(s) creee(s)",
                activityId, cancelled, created);
        return new Outcome(true, cancelled, created);
    }

    private boolean createDerivedInteraction(Activity activity, Participation p, Instant createdAt) {
        String ownerId;
        if (p.getParticipantRole() == UserRole.RETIREE && p.getParticipantUserId() != null) {
            ownerId = p.getParticipantUserId();          // le participant retraite lui-meme
        } else if (p.getContact() != null && activity.getOrganizerRole() == UserRole.RETIREE) {
            ownerId = activity.getOrganizerId();         // proche invite par un organisateur retraite
        } else {
            return false;                                // aucun proprietaire eligible
        }
        if (interactionRepository.existsByParticipationId(p.getId())) {
            return false;                                // deja creee : pas de doublon
        }
        long minutes = Duration.between(activity.getStartDateTime(), activity.getEndDateTime()).toMinutes();
        if (minutes <= 0) {
            return false;
        }
        Integer duration = (int) Math.min(minutes, Integer.MAX_VALUE);
        Contact contact = ownerId.equals(activity.getOrganizerId()) ? p.getContact() : null;
        Interaction interaction = new Interaction(ownerId, contact, p, InteractionType.ACTIVITY,
                activity.getStartDateTime(), duration, DataSource.DERIVED, createdAt);
        interactionRepository.save(interaction);
        return true;
    }
}