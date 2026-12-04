package tn.esprit.ms5.dto.activity;

import java.time.LocalDateTime;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.esprit.ms5.entity.enums.ActivityCategory;
import tn.esprit.ms5.entity.enums.ActivityType;
import tn.esprit.ms5.entity.enums.ActivityVisibility;

/**
 * Creation d'une activite. L'organisateur (id, nom, role) n'est JAMAIS lu ici : il vient de
 * l'utilisateur authentifie. Dates en heure de Tunis, format 2026-12-20T15:00:00.
 * Le caractere "debut dans le futur" est verifie par le service (il depend de l'horloge).
 */
public record ActivityCreateRequest(
        @NotBlank(message = "Le titre est obligatoire")
        @Size(max = 200, message = "Le titre ne doit pas depasser 200 caracteres")
        String title,

        @Size(max = 2000, message = "La description ne doit pas depasser 2000 caracteres")
        String description,

        @NotNull(message = "La categorie est obligatoire")
        ActivityCategory category,

        @NotNull(message = "Le type est obligatoire")
        ActivityType type,

        @NotNull(message = "La visibilite est obligatoire")
        ActivityVisibility visibility,

        @Size(max = 200, message = "Le lieu ne doit pas depasser 200 caracteres")
        String location,

        @Size(max = 100, message = "La ville ne doit pas depasser 100 caracteres")
        String city,

        @NotNull(message = "La date de debut est obligatoire")
        LocalDateTime startDateTime,

        @NotNull(message = "La date de fin est obligatoire")
        LocalDateTime endDateTime,

        @NotNull(message = "La capacite maximale est obligatoire")
        @Min(value = 1, message = "La capacite maximale doit etre d'au moins 1")
        Integer maxCapacity
) {
    @AssertTrue(message = "La date de fin doit etre apres la date de debut")
    public boolean isEndAfterStart() {
        return startDateTime == null || endDateTime == null || endDateTime.isAfter(startDateTime);
    }
}