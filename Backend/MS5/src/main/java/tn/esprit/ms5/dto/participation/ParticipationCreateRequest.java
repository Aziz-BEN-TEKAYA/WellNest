package tn.esprit.ms5.dto.participation;

import jakarta.validation.constraints.Size;

/** Demande de participation. Le corps est facultatif ; le participant est l'utilisateur connecte. */
public record ParticipationCreateRequest(
        @Size(max = 300, message = "Le message ne doit pas depasser 300 caracteres")
        String message
) {
}