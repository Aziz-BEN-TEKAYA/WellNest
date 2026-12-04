package tn.esprit.ms5.entity.enums;

/**
 * Nature du lien avec le retraite. Valeurs PROPOSEES (le document de reference ne les fixe pas) :
 * a faire valider par l'equipe. Stockees en texte (EnumType.STRING) : l'ordre n'a aucune importance.
 */
public enum ContactType {
    FAMILY,
    FRIEND,
    NEIGHBOR,
    PROFESSIONAL,
    OTHER
}
