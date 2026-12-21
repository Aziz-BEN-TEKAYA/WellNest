package tn.esprit.ms5.dto.visit;

import java.time.LocalDateTime;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Champs modifiables d'une visite PLANIFIEE. Ni le contact, ni le statut ne se changent ici. */
public record VisitUpdateRequest(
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