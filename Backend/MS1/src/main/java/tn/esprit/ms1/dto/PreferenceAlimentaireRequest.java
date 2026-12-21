package tn.esprit.ms1.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tn.esprit.ms1.entity.TypePreference;

/** Preference ou restriction recue. Sans « important » : false. */
public record PreferenceAlimentaireRequest(
        @NotBlank String utilisateurId,
        @NotBlank String libelle,
        @NotNull TypePreference type,
        Boolean important,
        String motCle
) {
}
