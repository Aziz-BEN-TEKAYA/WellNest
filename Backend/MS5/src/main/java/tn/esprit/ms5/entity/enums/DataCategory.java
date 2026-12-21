package tn.esprit.ms5.entity.enums;

/**
 * Categorie d'informations que le retraite peut accepter de partager avec un contact.
 * Valeurs PROPOSEES : une par domaine metier de WellNest, a faire valider par l'equipe
 * (c'est un contrat commun avec les autres modules). Une permission = un contact + une categorie.
 */
public enum DataCategory {
    HEALTH_PROFILE,
    PHYSICAL_ACTIVITY,
    NUTRITION,
    SLEEP_WELLNESS,
    SOCIAL_ACTIVITY,
    HOME_SAFETY
}
