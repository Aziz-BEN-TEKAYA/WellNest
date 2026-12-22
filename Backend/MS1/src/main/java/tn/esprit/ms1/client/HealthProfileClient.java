package tn.esprit.ms1.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Communication SYNCHRONE avec Health Profile (MS3) : un repas qui contient un allergene est refuse.
 * name = "MS3" : nom Eureka. Chaque appel passe par un circuit breaker : si MS3 est arrete ou lent,
 * le fallback repond a sa place et MS1 continue de fonctionner.
 */
@FeignClient(name = "MS3", path = "/api/health", fallbackFactory = HealthProfileClientFallbackFactory.class)
public interface HealthProfileClient {

    @GetMapping("/profiles/user/{userId}/allergies")
    UserAllergies allergies(@PathVariable("userId") String userId);
}
