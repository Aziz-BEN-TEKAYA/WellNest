package tn.esprit.ms5.dto.interaction;

import java.time.LocalDateTime;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import tn.esprit.ms5.entity.enums.InteractionType;

/**
 * Enregistrement manuel d'un echange REELLEMENT effectue. Le contact vient de l'URL ; la source
 * (MANUAL), le proprietaire et la date d'enregistrement sont determines par le backend.
 * Une interaction ne peut pas etre datee dans le futur (verifie par le service).
 */
public record InteractionCreateRequest(
        @NotNull(message = "Le type d'interaction est obligatoire")
        InteractionType interactionType,

        @NotNull(message = "La date de l'interaction est obligatoire")
        LocalDateTime occurredAt,

        @Positive(message = "La duree doit etre positive")
        @Max(value = 1440, message = "La duree ne doit pas depasser 1440 minutes")
        Integer durationMinutes,

        @Size(max = 500, message = "Les notes ne doivent pas depasser 500 caracteres")
        String notes
) {
}