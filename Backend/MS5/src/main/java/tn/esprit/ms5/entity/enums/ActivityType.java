package tn.esprit.ms5.entity.enums;

/**
 * FORMAT d'une activite : comment elle se deroule. Complete ActivityCategory (la thematique).
 * Exemple : une marche (SPORT_MOVEMENT) est une sortie (OUTING).
 */
public enum ActivityType {
    /** Sortie avec deplacement vers un lieu. */
    OUTING,
    /** Atelier ou cours pratique encadre. */
    WORKSHOP,
    /** Rencontre conviviale : cafe, gouter, repas. */
    GATHERING,
    /** Causerie, conference, debat. */
    TALK,
    /** Spectacle, concert, fete. */
    EVENT,
    /** Rencontre en visio : la ville est alors facultative. */
    ONLINE_MEETING,
    /** Hors liste. */
    OTHER
}