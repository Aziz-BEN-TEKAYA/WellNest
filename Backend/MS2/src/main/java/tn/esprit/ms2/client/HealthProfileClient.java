package tn.esprit.ms2.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Communication SYNCHRONE avec Health Profile (MS3).
 *
 * - name = "MS3" : nom Eureka ; l'adresse reelle (IP:port) est trouvee par Eureka
 *   et repartie par Spring Cloud LoadBalancer s'il y a plusieurs instances.
 * - Chaque appel passe par un circuit breaker Resilience4j : si MS3 est arrete, trop lent
 *   ou renvoie une erreur, le fallback repond a sa place (mode prudent).
 */
@FeignClient(name = "MS3", path = "/api/health", fallbackFactory = HealthProfileClientFallbackFactory.class)
public interface HealthProfileClient {

    @GetMapping("/profiles/user/{userId}/activity-clearance")
    HealthClearance getActivityClearance(@PathVariable("userId") String userId);
}
