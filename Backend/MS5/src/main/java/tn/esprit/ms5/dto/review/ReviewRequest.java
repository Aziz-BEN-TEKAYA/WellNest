package tn.esprit.ms5.dto.review;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Creation ou modification d'un avis : note de 1 a 5 et commentaire facultatif. */
public record ReviewRequest(
        @NotNull(message = "La note est obligatoire")
        @Min(value = 1, message = "La note doit etre comprise entre 1 et 5")
        @Max(value = 5, message = "La note doit etre comprise entre 1 et 5")
        Integer rating,

        @Size(max = 1000, message = "Le commentaire ne doit pas depasser 1000 caracteres")
        String comment
) {
}