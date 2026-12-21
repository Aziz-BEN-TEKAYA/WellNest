package tn.esprit.ms2.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Active @Scheduled (taches planifiees, package scheduler). Pool "ms2-job-" regle dans
 * application.properties (spring.task.scheduling.*). wellnest.scheduling.enabled=false les coupe (tests).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "wellnest.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
