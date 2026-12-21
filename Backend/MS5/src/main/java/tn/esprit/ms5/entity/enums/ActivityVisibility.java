package tn.esprit.ms5.entity.enums;

/**
 * Qui peut decouvrir une activite.
 * CATALOG : visible de tous les utilisateurs autorises dans le catalogue.
 * INVITATION_ONLY : jamais dans le catalogue ; visible seulement de l'organisateur
 * (et, plus tard en T4, des personnes invitees). Un SPECIALIST ne peut creer que du CATALOG.
 */
public enum ActivityVisibility {
    CATALOG,
    INVITATION_ONLY
}