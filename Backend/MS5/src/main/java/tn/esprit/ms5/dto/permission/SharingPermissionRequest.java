package tn.esprit.ms5.dto.permission;

import jakarta.validation.constraints.NotNull;

/** Corps minimal d'une demande d'octroi ou de revocation. La categorie vient de l'URL. */
public record SharingPermissionRequest(
        @NotNull(message = "Le champ granted est obligatoire")
        Boolean granted
) {
}
