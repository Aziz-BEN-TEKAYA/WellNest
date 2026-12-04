package tn.esprit.ms5.entity.enums;

/**
 * PENDING : en attente de reponse. ACCEPTED : inscrit. REJECTED : refuse par la personne qui devait repondre.
 * CANCELLED : retire (desistement, invitation retiree). Valeurs PROPOSEES : le UML ne les fixe pas.
 */
public enum ParticipationStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    CANCELLED
}