package tn.esprit.ms5.dto.participation;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

/**
 * Invitation : soit un contact de votre carnet (retraite organisateur : cas B ou C), soit l'identifiant
 * d'un retraite qui vous a enregistre comme aidant (aidant organisateur : cas D). Un seul des deux.
 */
public record InvitationCreateRequest(
        Long contactId,

        @Size(max = 100, message = "L'identifiant du retraite ne doit pas depasser 100 caracteres")
        String inviteeUserId,

        @Size(max = 300, message = "Le message ne doit pas depasser 300 caracteres")
        String message
) {
    @AssertTrue(message = "Indiquez soit un contact, soit l'identifiant d'un retraite (un seul des deux)")
    public boolean isExactlyOneTarget() {
        boolean hasContact = contactId != null;
        boolean hasUser = inviteeUserId != null && !inviteeUserId.isBlank();
        return hasContact != hasUser;
    }
}