package tn.esprit.ms1.dto;

import tn.esprit.ms1.entity.TypePreference;

public record PreferenceAlimentaireResponse(
        String id,
        String utilisateurId,
        String libelle,
        TypePreference type,
        boolean important,
        String motCle
) {
}
