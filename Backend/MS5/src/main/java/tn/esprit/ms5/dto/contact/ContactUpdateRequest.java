package tn.esprit.ms5.dto.contact;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.esprit.ms5.entity.enums.ContactType;

/** Champs modifiables d'un contact actif. Ce DTO ne permet ni reactivation ni changement
 * du proprietaire, du compte lie ou des dates techniques. */
public record ContactUpdateRequest(
        @NotBlank(message = "Le prenom est obligatoire")
        @Size(max = 100, message = "Le prenom ne doit pas depasser 100 caracteres")
        String firstName,

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100, message = "Le nom ne doit pas depasser 100 caracteres")
        String lastName,

        @Size(max = 100, message = "La relation ne doit pas depasser 100 caracteres")
        String relationLabel,

        @NotNull(message = "Le type de contact est obligatoire")
        ContactType contactType,

        boolean caregiver,

        @Size(max = 30, message = "Le telephone ne doit pas depasser 30 caracteres")
        String phone,

        @Email(message = "L'adresse e-mail n'est pas valide")
        @Size(max = 254, message = "L'e-mail ne doit pas depasser 254 caracteres")
        String email
) {
    @AssertTrue(message = "Un numero de telephone ou une adresse e-mail est obligatoire")
    public boolean isPhoneOrEmailProvided() {
        return hasText(phone) || hasText(email);
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
