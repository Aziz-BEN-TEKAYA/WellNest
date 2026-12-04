package tn.esprit.apigateway.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Configuration;

/**
 * Atelier 6, partie 3, question 3 : strategie Random appliquee UNIQUEMENT a MS2.
 * <p>
 * Par defaut, Spring Cloud LoadBalancer utilise Round Robin pour tous les services.
 * {@code @LoadBalancerClient} remplace cette strategie pour le seul service "MS2"
 * (nom dans Eureka) par celle definie dans {@link Ms2RandomLoadBalancerConfig}.
 * <p>
 * Interrupteur pour la demonstration : wellnest.loadbalancer.ms2-random=false
 * (application.properties) revient au Round Robin, pour observer la difference (question 2.b).
 */
@Configuration
@ConditionalOnProperty(name = "wellnest.loadbalancer.ms2-random", havingValue = "true", matchIfMissing = true)
@LoadBalancerClient(name = "MS2", configuration = Ms2RandomLoadBalancerConfig.class)
public class LoadBalancerConfig {
}
