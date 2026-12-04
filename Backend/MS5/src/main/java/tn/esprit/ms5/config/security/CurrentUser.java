package tn.esprit.ms5.config.security;

/**
 * L'utilisateur qui appelle l'API : identifiant (le "sub" Keycloak), nom d'affichage et role.
 * C'est l'UNIQUE representation de l'utilisateur courant dans le code metier : qu'il vienne
 * d'un vrai JWT ou du profil dev, les services recevront le meme objet.
 */
public record CurrentUser(String userId, String displayName, SecurityRole role) {
}
