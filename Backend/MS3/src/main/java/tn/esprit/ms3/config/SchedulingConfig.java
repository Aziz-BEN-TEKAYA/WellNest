package tn.esprit.ms3.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Active @Scheduled (package scheduler). wellnest.scheduling.enabled=false le coupe (tests). */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "wellnest.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
