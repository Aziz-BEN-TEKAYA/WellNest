package tn.esprit.ms2.scheduler;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms2.entity.ActivitySession;
import tn.esprit.ms2.entity.DailyActivitySummary;
import tn.esprit.ms2.entity.MobilityAlert;
import tn.esprit.ms2.entity.enums.AlertType;
import tn.esprit.ms2.entity.enums.DataSource;
import tn.esprit.ms2.repository.ActivitySessionRepository;
import tn.esprit.ms2.repository.ActivityTypeRepository;
import tn.esprit.ms2.repository.DailyActivitySummaryRepository;
import tn.esprit.ms2.repository.MobilityAlertRepository;
import tn.esprit.ms2.service.MobilityMonitoringService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Traitements des taches planifiees, appeles directement (les taches sont coupees dans les tests). */
@SpringBootTest
@Transactional
class MobilityMonitoringTests {

    private static final LocalDate DAY = LocalDate.of(2025, 3, 10);
    private static final String SENIOR = "senior-monitoring";
    private static final String NOUVEAU_SENIOR = "senior-sans-historique";

    @Autowired
    private MobilityMonitoringService monitoringService;
    @Autowired
    private DailyActivitySummaryRepository summaryRepository;
    @Autowired
    private MobilityAlertRepository alertRepository;
    @Autowired
    private ActivitySessionRepository sessionRepository;
    @Autowired
    private ActivityTypeRepository activityTypeRepository;

    private void summary(String userId, LocalDate date, int steps, int sedentaryMinutes) {
        summaryRepository.save(DailyActivitySummary.builder().userId(userId).date(date).steps(steps)
                .activeMinutes(60).sedentaryMinutes(sedentaryMinutes).source(DataSource.SYNTHETIC).build());
    }

    private void history(String userId, int days) {
        for (int i = 1; i <= days; i++) {
            summary(userId, DAY.minusDays(i), 5000 + (i % 3) * 100, 300);
        }
    }

    @Test
    void uneJourneeTresInferieureALaMedianeLeveLesAlertes() {
        history(SENIOR, 10);
        summary(SENIOR, DAY, 2000, 500);

        assertThat(monitoringService.detectMobilityDrops(DAY)).isEqualTo(2);

        List<MobilityAlert> alerts = alertRepository.findByUserIdOrderByDetectedOnDesc(SENIOR);
        assertThat(alerts).extracting(MobilityAlert::getAlertType)
                .containsExactlyInAnyOrder(AlertType.STEP_DROP, AlertType.SEDENTARY_INCREASE);
        MobilityAlert steps = alerts.stream().filter(a -> a.getAlertType() == AlertType.STEP_DROP).findFirst().orElseThrow();
        assertThat(steps.getBaselineValue()).isEqualTo(5100);
        assertThat(steps.getObservedValue()).isEqualTo(2000);
        assertThat(steps.getDeviationPercent()).isEqualTo(-60.8);
    }

    @Test
    void relancerLaTacheLeMemeJourNeCreePasDeDoublon() {
        history(SENIOR, 10);
        summary(SENIOR, DAY, 2000, 300);

        assertThat(monitoringService.detectMobilityDrops(DAY)).isEqualTo(1);
        assertThat(monitoringService.detectMobilityDrops(DAY)).isZero();
        assertThat(alertRepository.findByUserIdOrderByDetectedOnDesc(SENIOR)).hasSize(1);
    }

    @Test
    void uneJourneeNormaleOuUnHistoriqueTropCourtNeLevePasDAlerte() {
        history(SENIOR, 10);
        summary(SENIOR, DAY, 4800, 320);
        history(NOUVEAU_SENIOR, 3);
        summary(NOUVEAU_SENIOR, DAY, 100, 900);

        assertThat(monitoringService.detectMobilityDrops(DAY)).isZero();
    }

    @Test
    void lHeureDeFinManquanteEstCompleteeAvecLaDuree() {
        LocalDateTime start = LocalDateTime.of(2025, 3, 10, 9, 0);
        ActivitySession session = new ActivitySession();
        session.setUserId(SENIOR);
        session.setStartTime(start);
        session.setDurationMinutes(45);
        session.setSource(DataSource.MANUAL);
        session.assignToActivityType(activityTypeRepository.findAll().get(0));
        session = sessionRepository.save(session);

        assertThat(monitoringService.completeMissingEndTimes()).isGreaterThanOrEqualTo(1);
        assertThat(sessionRepository.findById(session.getId()).orElseThrow().getEndTime())
                .isEqualTo(start.plusMinutes(45));
    }
}
