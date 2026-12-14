package tn.esprit.ms2.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.ms2.dto.DailyRecommendationResponse;
import tn.esprit.ms2.service.DailyRecommendationService;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/activity/recommendations")
@RequiredArgsConstructor
@Tag(name = "Recommandations", description = "Activites adaptees au senior : consignes, mobilite, sommeil (Kafka) et sante (Feign)")
public class DailyRecommendationController {

    private final DailyRecommendationService recommendationService;

    @GetMapping("/daily")
    @Operation(summary = "Activites recommandees du jour",
            description = "Croise les consignes et alertes de mobilite (Physical Activity), les nuits difficiles "
                    + "recues de Sleep & Wellness (Kafka) et l'etat de sante fourni par Health Profile (appel "
                    + "synchrone protege par un circuit breaker : mode prudent si le service est indisponible).")
    public DailyRecommendationResponse daily(
            @RequestParam String userId,
            @Parameter(description = "Jour vise (par defaut aujourd'hui)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return recommendationService.recommend(userId, date == null ? LocalDate.now() : date);
    }
}
