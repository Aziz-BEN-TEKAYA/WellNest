package tn.esprit.ms2.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms2.entity.SleepRecoverySignal;
import tn.esprit.ms2.event.PoorNightDetectedEvent;
import tn.esprit.ms2.repository.SleepRecoverySignalRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

/** Enregistre et interroge les nuits difficiles recues de Sleep & Wellness. */
@Slf4j
@Service
@RequiredArgsConstructor
public class SleepRecoveryService {

    private final SleepRecoverySignalRepository repository;

    /**
     * Enregistre l'evenement (idempotent : un eventId deja connu est ignore).
     * @return true si l'evenement etait nouveau
     */
    @Transactional
    public boolean record(PoorNightDetectedEvent event) {
        if (event.eventId() == null || event.userId() == null || event.sleepDate() == null) {
            log.warn("Evenement sommeil incomplet ignore : {}", event);
            return false;
        }
        if (repository.existsByEventId(event.eventId())) {
            log.info("Evenement sommeil {} deja traite : ignore", event.eventId());
            return false;
        }
        repository.save(SleepRecoverySignal.builder()
                .eventId(event.eventId())
                .userId(event.userId())
                .sleepDate(event.sleepDate())
                .sleepQuality(event.sleepQuality())
                .nightWakings(event.nightWakings())
                .durationMinutes(event.durationMinutes())
                .receivedAt(Instant.now())
                .build());
        return true;
    }

    /** Nuit difficile la veille ou la nuit du jour donne (coucher apres minuit). */
    @Transactional(readOnly = true)
    public Optional<SleepRecoverySignal> poorNightBefore(String userId, LocalDate day) {
        return repository.findByUserIdAndSleepDateBetweenOrderBySleepDateDesc(userId, day.minusDays(1), day)
                .stream().findFirst();
    }
}
