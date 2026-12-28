package tn.esprit.ms3.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** Ce que le/la retraite(e) peut modifier dans son passeport. Le jeton et le profil ne viennent jamais du client. */
public record EmergencyPassRequest(
        @Pattern(regexp = "^(A|B|AB|O)[+-]$", message = "Groupe sanguin invalide (ex. A+, O-)") String bloodType,
        @Size(max = 1000) String allergies,
        @Size(max = 1000) String treatments,
        @Size(max = 120) String emergencyContactName,
        @Pattern(regexp = "^[+0-9 ]{8,20}$", message = "Numero de telephone invalide") String emergencyContactPhone,
        boolean active,
        @Future LocalDateTime expiresAt) {
}
