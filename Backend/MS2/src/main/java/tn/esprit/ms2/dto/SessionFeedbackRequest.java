package tn.esprit.ms2.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Avis du senior sur une seance d'activite. */
public record SessionFeedbackRequest(
        @NotNull(message = "La note est obligatoire")
        @Min(value = 1, message = "La note doit etre comprise entre 1 et 5")
        @Max(value = 5, message = "La note doit etre comprise entre 1 et 5")
        Integer rating,

        @Size(max = 500, message = "Le commentaire ne doit pas depasser 500 caracteres")
        String comment,

        /** Recommande l'activite a ses proches (facultatif) */
        Boolean recommended
) {
}
