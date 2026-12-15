package tn.esprit.ms2.scheduler;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.ms2.service.MobilityMonitoringService;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Spring Scheduler : taches automatiques de Physical Activity.
 *
 * - cron       : a heure fixe (chaque matin, controle de la journee d'hier) ;
 * - fixedDelay : X minutes APRES la fin de l'execution precedente (pas de chevauchement) ;
 *   (fixedRate, lui, relance toutes les X minutes depuis le DEBUT de l'execution precedente).
 *
 * Les reglages sont dans application.properties (wellnest.jobs.*).
 * wellnest.scheduling.enabled=false desactive les taches (tests).
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "wellnest.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class MobilityMonitoringJobs {

    static final String ZONE = "Africa/Tunis";

    private final MobilityMonitoringService monitoringService;

    /** Chaque jour a 6 h 30 : alertes de baisse de mobilite pour la journee d'hier. */
    @Scheduled(cron = "${wellnest.jobs.mobility-check.cron:0 30 6 * * *}", zone = ZONE)
    public void dailyMobilityCheck() {
        monitoringService.detectMobilityDrops(LocalDate.now(ZoneId.of(ZONE)).minusDays(1));
    }

    /** Toutes les 15 min (1 min apres le demarrage) : heures de fin manquantes. */
    @Scheduled(initialDelayString = "${wellnest.jobs.complete-end-times.initial-delay:PT1M}",
            fixedDelayString = "${wellnest.jobs.complete-end-times.delay:PT15M}")
    public void completeMissingEndTimes() {
        monitoringService.completeMissingEndTimes();
    }
}
