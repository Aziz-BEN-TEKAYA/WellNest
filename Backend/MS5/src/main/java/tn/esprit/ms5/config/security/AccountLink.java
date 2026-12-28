package tn.esprit.ms5.config.security;

/**
 * Ce qu'il faut pour relier un proche a son compte, lu dans le JWT Keycloak :
 * l'e-mail du compte (claim "email") et la personne retraitee suivie (claim "followed_user_id",
 * attribut followedUserId donne par l'administrateur quand il valide l'inscription).
 */
public record AccountLink(String email, String followedUserId) {
}
