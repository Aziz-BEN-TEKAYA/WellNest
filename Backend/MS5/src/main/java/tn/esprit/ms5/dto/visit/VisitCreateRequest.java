package tn.esprit.ms5.dto.visit;

import java.time.LocalDateTime;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Planification d'une visite. Le contact vient de l'URL, le proprietaire et les dates techniques
 * sont determines par le backend. Dates en heure locale de Tunis, format 2026-12-01T15:00:00.
 * Le caractere "dans le futur" est verifie par le service (il depend de l'horloge).
 */
public record VisitCreateRequest(
        @NotBlank(message = "Le titre est obligatoire")
        @Size(max = 200, message = "Le titre ne doit pas depasser 200 caracteres")
        String title,

        @NotNull(message = "La date de debut est obligatoire")
        LocalDateTime scheduledStart,

        LocalDateTime scheduledEnd,

        @Size(max = 200, message = "Le lieu ne doit pas depasser 200 caracteres")
        String location,

        @Size(max = 500, message = "Les notes ne doivent pas depasser 500 caracteres")
        String notes
) {
    @AssertTrue(message = "La date de fin doit etre apres la date de debut")
    public boolean isEndAfterStart() {
        return scheduledEnd == null || scheduledStart == null || scheduledEnd.isAfter(scheduledStart);
    }
}