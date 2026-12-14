package tn.esprit.ms2.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms2.client.HealthClearance;
import tn.esprit.ms2.client.HealthProfileClient;
import tn.esprit.ms2.dto.DailyRecommendationResponse;
import tn.esprit.ms2.dto.RecommendedActivity;
import tn.esprit.ms2.entity.ActivityType;
import tn.esprit.ms2.entity.ActivityRestriction;
import tn.esprit.ms2.entity.Category;
import tn.esprit.ms2.entity.MobilityAlert;
import tn.esprit.ms2.entity.enums.AlertStatus;
import tn.esprit.ms2.entity.enums.IntensityLevel;
import tn.esprit.ms2.repository.ActivityRestrictionRepository;
import tn.esprit.ms2.repository.ActivitySessionRepository;
import tn.esprit.ms2.repository.ActivityTypeRepository;
import tn.esprit.ms2.repository.MobilityAlertRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Fonctionnalite avancee « Activites recommandees du jour ».
 *
 * L'intensite maximale part de HIGH et ne peut que baisser. Quatre sources de donnees :
 *  1. Consignes (ActivityRestriction, donnees de MS2)      -> intensite max + categories exclues
 *  2. Alertes de mobilite non traitees (donnees de MS2)    -> MODERATE max
 *  3. Nuit difficile (recue de Sleep & Wellness par KAFKA) -> LOW max
 *  4. Etat de sante (appel FEIGN a Health Profile)         -> TO_WATCH : MODERATE max ;
 *     pas de profil ou service indisponible (fallback)     -> MODERATE max (mode prudent)
 * Puis tri selon l'avis des seniors (note moyenne des seances), les mieux notees d'abord.
 */
@Service
@RequiredArgsConstructor
public class DailyRecommendationService {

    private final HealthProfileClient healthProfileClient;
    private final SleepRecoveryService sleepRecoveryService;
    private final ActivityRestrictionRepository restrictionRepository;
    private final MobilityAlertRepository alertRepository;
    private final ActivityTypeRepository activityTypeRepository;
    private final ActivitySessionRepository sessionRepository;

    @Transactional(readOnly = true)
    public DailyRecommendationResponse recommend(String userId, LocalDate date) {
        Limits limits = new Limits();

        // 1. Consignes personnelles ou professionnelles
        for (ActivityRestriction restriction : restrictionRepository.findByUserId(userId)) {
            if (restriction.getMaxIntensity() != null) {
                limits.cap(restriction.getMaxIntensity(), "Consigne " + label(restriction)
                        + " : intensite " + restriction.getMaxIntensity() + " maximum");
            }
            for (Category category : restriction.getExcludedCategories()) {
                if (limits.excludedCategoryIds.add(category.getId())) {
                    limits.reasons.add("Consigne " + label(restriction) + " : categorie « "
                            + category.getName() + " » exclue");
                }
            }
        }

        // 2. Alerte de mobilite encore ouverte
        List<MobilityAlert> openAlerts = alertRepository.findByUserIdAndStatusOrderByDetectedOnDesc(userId, AlertStatus.NEW);
        if (!openAlerts.isEmpty()) {
            MobilityAlert latest = openAlerts.get(0);
            limits.cap(IntensityLevel.MODERATE, "Alerte de mobilite en cours (" + latest.getAlertType() + ", "
                    + latest.getDeviationPercent() + " %) : reprise progressive");
        }

        // 3. Nuit difficile signalee par Sleep & Wellness (Kafka)
        sleepRecoveryService.poorNightBefore(userId, date).ifPresent(night ->
                limits.cap(IntensityLevel.LOW, "Nuit difficile le " + night.getSleepDate()
                        + " (signalee par Sommeil & Bien-etre) : activite douce conseillee"));

        // 4. Etat de sante (appel synchrone a Health Profile, avec circuit breaker)
        HealthClearance health = healthProfileClient.getActivityClearance(userId);
        if (!HealthClearance.STABLE.equals(health.status())) {
            List<String> healthReasons = health.reasons().isEmpty()
                    ? List.of("Profil sante : " + health.status()) : health.reasons();
            limits.cap(IntensityLevel.MODERATE, healthReasons.get(0));
            healthReasons.stream().skip(1).forEach(limits.reasons::add);
        }

        // 5. Avis des seniors : les activites les mieux notees d'abord (puis par nom)
        Map<Long, ActivitySessionRepository.ActivityRating> ratings = sessionRepository.ratingsByActivityType().stream()
                .collect(Collectors.toMap(ActivitySessionRepository.ActivityRating::getActivityTypeId, r -> r));

        List<RecommendedActivity> activities = activityTypeRepository.search(null, null, true).stream()
                .filter(type -> type.getIntensity() == null || type.getIntensity().compareTo(limits.maxIntensity) <= 0)
                .filter(type -> type.getCategory() == null || !limits.excludedCategoryIds.contains(type.getCategory().getId()))
                .map(type -> toRecommended(type, ratings.get(type.getId())))
                .sorted(Comparator.comparing(RecommendedActivity::averageRating, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(RecommendedActivity::name))
                .toList();

        return new DailyRecommendationResponse(userId, date, limits.maxIntensity, health.status(),
                List.copyOf(limits.reasons), activities);
    }

    private static RecommendedActivity toRecommended(ActivityType type, ActivitySessionRepository.ActivityRating rating) {
        Double average = rating == null || rating.getAverageRating() == null
                ? null : Math.round(rating.getAverageRating() * 10) / 10.0;
        return new RecommendedActivity(type.getId(), type.getName(), type.getIntensity(),
                type.getCategory() == null ? null : type.getCategory().getId(),
                type.getCategory() == null ? null : type.getCategory().getName(),
                average, rating == null ? 0 : rating.getReviewCount());
    }

    private static String label(ActivityRestriction restriction) {
        return switch (restriction.getOrigin()) {
            case PERSONAL -> "personnelle";
            case PROFESSIONAL -> "d'un professionnel";
        };
    }

    /** Intensite maximale (ne fait que baisser) et justification de chaque baisse. */
    private static final class Limits {
        private IntensityLevel maxIntensity = IntensityLevel.HIGH;
        private final List<String> reasons = new ArrayList<>();
        private final Set<Long> excludedCategoryIds = new HashSet<>();

        void cap(IntensityLevel level, String reason) {
            if (level.compareTo(maxIntensity) < 0) {
                maxIntensity = level;
            }
            reasons.add(reason);
        }
    }
}
