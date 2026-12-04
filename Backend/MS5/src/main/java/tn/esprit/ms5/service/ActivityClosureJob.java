package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import tn.esprit.ms5.repository.ActivityRepository;

/**
 * T5.1 : planificateur de cloture automatique, toutes les 15 minutes (PT15M), heure de Tunis.
 * Une erreur sur une activite n'empeche pas les autres.
 */
@Component
public class ActivityClosureJob {

    private static final Logger log = LoggerFactory.getLogger(ActivityClosureJob.class);

    public record Summary(int eligible, int closed, int skipped, int failed,
                          int cancelledParticipations, int interactionsCreated) {
    }

    private final ActivityRepository activityRepository;
    private final ActivityClosureProcessor processor;
    private final Clock clock;

    public ActivityClosureJob(ActivityRepository activityRepository, ActivityClosureProcessor processor, Clock clock) {
        this.activityRepository = activityRepository;
        this.processor = processor;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${ms5.scheduling.activity-closure.fixed-delay:PT15M}",
            initialDelayString = "${ms5.scheduling.activity-closure.initial-delay:PT1M}")
    public void scheduledRun() {
        runOnce();
    }

    public Summary runOnce() {
        log.info("Cloture automatique : debut d'execution");
        List<Long> ids = activityRepository.findClosableIds(LocalDateTime.now(clock));
        log.info("Cloture automatique : {} activite(s) eligible(s)", ids.size());
        int closed = 0, skipped = 0, failed = 0, cancelled = 0, created = 0;
        for (Long id : ids) {
            try {
                ActivityClosureProcessor.Outcome outcome = processor.close(id);
                if (outcome.closed()) {
                    closed++;
                    cancelled += outcome.cancelledParticipations();
                    created += outcome.interactionsCreated();
                } else {
                    skipped++;
                }
            } catch (Exception e) {
                failed++;
                log.error("Cloture automatique : echec pour l'activite {} ({}), reprise au prochain passage",
                        id, e.getClass().getSimpleName(), e);
            }
        }
        Summary summary = new Summary(ids.size(), closed, skipped, failed, cancelled, created);
        log.info("Cloture automatique : fin ({})", summary);
        return summary;
    }
}