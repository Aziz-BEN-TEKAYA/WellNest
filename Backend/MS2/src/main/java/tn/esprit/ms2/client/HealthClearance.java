package tn.esprit.ms2.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * Reponse de Health Profile (MS3) : GET /api/health/profiles/user/{userId}/activity-clearance.
 *
 * status renvoye par MS3 :
 *  - STABLE   : aucune mesure a surveiller -> pas de limite cote sante
 *  - TO_WATCH : au moins une mesure recente a surveiller -> intensite MODERATE maximum
 * status ajoutes par MS2 (fallback, jamais envoyes par MS3) :
 *  - NO_PROFILE  : le senior n'a pas encore de profil sante (404)
 *  - UNAVAILABLE : MS3 injoignable ou trop lent (circuit breaker)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record HealthClearance(String userId, String status, List<String> reasons) {

    public static final String STABLE = "STABLE";
    public static final String TO_WATCH = "TO_WATCH";
    public static final String NO_PROFILE = "NO_PROFILE";
    public static final String UNAVAILABLE = "UNAVAILABLE";

    public List<String> reasons() {
        return reasons == null ? List.of() : reasons;
    }
}
