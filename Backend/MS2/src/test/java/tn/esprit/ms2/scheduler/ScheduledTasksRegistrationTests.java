package tn.esprit.ms2.scheduler;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.scheduling.config.Task;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.ms2.service.MobilityMonitoringService;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Avec wellnest.scheduling.enabled=true, les deux taches sont bien planifiees (cron et fixedDelay). */
@SpringBootTest
@TestPropertySource(properties = {
        "wellnest.scheduling.enabled=true",
        "wellnest.jobs.complete-end-times.initial-delay=PT1H"
})
class ScheduledTasksRegistrationTests {

    @Autowired
    private ScheduledTaskHolder scheduledTasks;

    @MockitoBean
    private MobilityMonitoringService monitoringService;

    @Test
    void lesDeuxTachesSontPlanifiees() {
        List<Task> tasks = scheduledTasks.getScheduledTasks().stream().map(ScheduledTask::getTask).toList();

        assertThat(tasks).filteredOn(CronTask.class::isInstance).map(CronTask.class::cast)
                .extracting(CronTask::getExpression).containsExactly("0 30 6 * * *");
        assertThat(tasks).filteredOn(FixedDelayTask.class::isInstance).map(FixedDelayTask.class::cast)
                .extracting(FixedDelayTask::getIntervalDuration).containsExactly(Duration.ofMinutes(15));
    }
}
