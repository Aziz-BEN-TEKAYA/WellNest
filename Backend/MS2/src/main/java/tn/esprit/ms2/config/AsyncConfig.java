package tn.esprit.ms2.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Active @Async : la methode annotee s'execute dans un autre thread (pool "ms2-async-"),
 * l'appelant n'attend pas la fin. Pool regle dans application.properties (spring.task.execution.*).
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}
