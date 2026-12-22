package tn.esprit.ms1.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * Reponse de Health Profile (MS3) : GET /api/health/profiles/user/{userId}/allergies
 * -> { "userId": "1", "allergies": ["Arachide", "Lactose"] }
 *
 * verified n'est jamais envoye par MS3 : il vaut false seulement dans la reponse de secours
 * (MS3 indisponible), c'est-a-dire que les allergies n'ont PAS pu etre verifiees.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UserAllergies(String userId, List<String> allergies, Boolean verified) {

    public List<String> allergies() {
        return allergies == null ? List.of() : allergies;
    }

    public boolean estVerifie() {
        return !Boolean.FALSE.equals(verified);
    }
}
