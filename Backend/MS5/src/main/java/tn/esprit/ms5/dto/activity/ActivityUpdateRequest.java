package tn.esprit.ms5.dto.activity;

import java.time.LocalDateTime;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.esprit.ms5.entity.enums.ActivityCategory;
import tn.esprit.ms5.entity.enums.ActivityType;

/**
 * Champs modifiables d'une activite SCHEDULED. Ni l'organisateur, ni la visibilite, ni le statut
 * ne se changent ici. "version" est celle lue dans ActivityResponse (verrouillage optimiste).
 */
public record ActivityUpdateRequest(
        @NotBlank(message = "Le titre est obligatoire")
        @Size(max = 200, message = "Le titre ne doit pas depasser 200 caracteres")
        String title,

        @Size(max = 2000, message = "La description ne doit pas depasser 2000 caracteres")
        String description,

        @NotNull(message = "La categorie est obligatoire")
        ActivityCategory category,

        @NotNull(message = "Le type est obligatoire")
        ActivityType type,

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
        Integer maxCapacity,

        @NotNull(message = "La version est obligatoire")
        Long version
) {
    @AssertTrue(message = "La date de fin doit etre apres la date de debut")
    public boolean isEndAfterStart() {
        return startDateTime == null || endDateTime == null || endDateTime.isAfter(startDateTime);
    }
}