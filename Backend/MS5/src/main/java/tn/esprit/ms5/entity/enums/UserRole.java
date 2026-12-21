package tn.esprit.ms5.entity.enums;

/**
 * Role METIER stocke en base (organizerRole, participantRole...). Figé à la création de la ligne.
 * ADMIN n'en fait volontairement pas partie : c'est uniquement un role de securite
 * (voir config.security.SecurityRole). Un administrateur n'organise ni ne participe a rien.
 * Utilise a partir de T3/T4 ; cree ici car aucun enum equivalent n'existait.
 */
public enum UserRole {
    RETIREE,
    CAREGIVER,
    SPECIALIST
}
