package tn.esprit.ms6.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Appel synchrone vers MS3 Health Profile, par son nom Eureka (jamais une URL). */
@FeignClient(name = "MS3", path = "/api/health", fallbackFactory = HealthClientFallbackFactory.class)
public interface HealthClient {

    @GetMapping("/profiles/user/{userId}/measurements/latest")
    LatestMeasurement latest(@PathVariable("userId") String userId, @RequestParam("type") String type);
}