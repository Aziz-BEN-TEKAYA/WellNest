package tn.esprit.ms5.dto.contact;

/**
 * Resultat du lien d'un compte : la personne retraitee suivie et le nombre de ses contacts
 * relies a ce compte (0 si elle n'a pas encore ajoute ce proche avec cet e-mail).
 */
public record AccountLinkResponse(String followedUserId, int linkedContacts) {
}
