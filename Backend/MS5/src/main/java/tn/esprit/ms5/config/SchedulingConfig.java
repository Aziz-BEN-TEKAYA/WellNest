package tn.esprit.ms5.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Active le planificateur Spring (@Scheduled).
 *
 * Il est pilote par la propriete ms5.scheduling.enabled (true par defaut, false dans les
 * tests pour qu'aucune tache ne tourne pendant un test). La tache de cloture automatique
 * des activites sera ajoutee dans la fonctionnalite "Activites" ; sa frequence viendra de
 * ms5.scheduling.activity-closure.fixed-delay (PT15M = toutes les 15 minutes).
 *
 * Le pool a un seul thread (spring.task.scheduling.pool.size=1) : deux taches planifiees
 * ne s'executent jamais en meme temps dans une meme instance.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "ms5.scheduling", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
