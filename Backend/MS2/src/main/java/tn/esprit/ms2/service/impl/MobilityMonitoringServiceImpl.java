package tn.esprit.ms2.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms2.dto.MobilityAlertRequest;
import tn.esprit.ms2.entity.ActivitySession;
import tn.esprit.ms2.entity.DailyActivitySummary;
import tn.esprit.ms2.entity.SedentaryPeriod;
import tn.esprit.ms2.entity.enums.AlertType;
import tn.esprit.ms2.repository.ActivitySessionRepository;
import tn.esprit.ms2.repository.DailyActivitySummaryRepository;
import tn.esprit.ms2.repository.MobilityAlertRepository;
import tn.esprit.ms2.repository.SedentaryPeriodRepository;
import tn.esprit.ms2.service.MobilityAlertCommandService;
import tn.esprit.ms2.service.MobilityMonitoringService;

import java.time.LocalDate;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Detection des baisses de mobilite :
 * - STEP_DROP : pas du jour < 70 % de la mediane des 28 jours precedents ;
 * - SEDENTARY_INCREASE : minutes assises du jour > 130 % de leur mediane.
 * Il faut au moins 7 jours d'historique pour avoir une reference fiable.
 *
 * Pas de @Transactional sur la detection : chaque alerte est creee dans sa propre transaction
 * (MobilityAlertCommandService.create), donc publiee dans Kafka des qu'elle est enregistree.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MobilityMonitoringServiceImpl implements MobilityMonitoringService {

    static final int BASELINE_DAYS = 28;
    static final int MIN_HISTORY_DAYS = 7;
    static final double STEP_DROP_RATIO = 0.70;
    static final double SEDENTARY_INCREASE_RATIO = 1.30;

    private final DailyActivitySummaryRepository summaryRepository;
    private final MobilityAlertRepository alertRepository;
    private final MobilityAlertCommandService alertCommandService;
    private final ActivitySessionRepository sessionRepository;
    private final SedentaryPeriodRepository sedentaryRepository;

    @Override
    public int detectMobilityDrops(LocalDate day) {
        int created = 0;
        for (String userId : summaryRepository.findUserIdsWithSummaryOn(day)) {
            created += checkUser(userId, day);
        }
        log.info("Controle de mobilite du {} : {} alerte(s) creee(s)", day, created);
        return created;
    }

    private int checkUser(String userId, LocalDate day) {
        DailyActivitySummary today = summaryRepository.findByUserIdAndDate(userId, day).orElse(null);
        List<DailyActivitySummary> history = summaryRepository.findByUserIdAndDateBetweenOrderByDateAsc(
                userId, day.minusDays(BASELINE_DAYS), day.minusDays(1));
        if (today == null || history.size() < MIN_HISTORY_DAYS) {
            return 0;
        }
        int created = 0;

        double medianSteps = median(history, DailyActivitySummary::getSteps);
        if (medianSteps > 0 && today.getSteps() < STEP_DROP_RATIO * medianSteps
                && raise(userId, day, AlertType.STEP_DROP, medianSteps, today.getSteps())) {
            created++;
        }

        double medianSedentary = median(history, DailyActivitySummary::getSedentaryMinutes);
        if (medianSedentary > 0 && today.getSedentaryMinutes() > SEDENTARY_INCREASE_RATIO * medianSedentary
                && raise(userId, day, AlertType.SEDENTARY_INCREASE, medianSedentary, today.getSedentaryMinutes())) {
            created++;
        }
        return created;
    }

    /** Cree l'alerte sauf si elle existe deja (la tache peut etre relancee le meme jour). */
    private boolean raise(String userId, LocalDate day, AlertType type, double baseline, double observed) {
        if (alertRepository.existsByUserIdAndDetectedOnAndAlertType(userId, day, type)) {
            return false;
        }
        alertCommandService.create(new MobilityAlertRequest(userId, day, type, baseline, observed, null));
        return true;
    }

    static double median(List<DailyActivitySummary> days, ToIntFunction<DailyActivitySummary> value) {
        int[] sorted = days.stream().mapToInt(value).sorted().toArray();
        int middle = sorted.length / 2;
        return sorted.length % 2 == 1 ? sorted[middle] : (sorted[middle - 1] + sorted[middle]) / 2.0;
    }

    @Override
    @Transactional
    public int completeMissingEndTimes() {
        List<ActivitySession> sessions = sessionRepository.findByEndTimeIsNullAndDurationMinutesGreaterThan(0);
        sessions.forEach(s -> s.setEndTime(s.getStartTime().plusMinutes(s.getDurationMinutes())));

        List<SedentaryPeriod> periods = sedentaryRepository.findByEndTimeIsNullAndDurationMinutesGreaterThan(0);
        periods.forEach(p -> p.setEndTime(p.getStartTime().plusMinutes(p.getDurationMinutes())));

        int completed = sessions.size() + periods.size();
        if (completed > 0) {
            log.info("Heure de fin completee pour {} seance(s) et {} periode(s) sedentaire(s)",
                    sessions.size(), periods.size());
        }
        return completed;
    }
}
