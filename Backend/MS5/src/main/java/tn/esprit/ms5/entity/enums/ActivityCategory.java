package tn.esprit.ms5.entity.enums;

/**
 * THEMATIQUE d'une activite : de quoi elle parle. Complete ActivityType (le format).
 * Ne pas confondre avec DataCategory (categories de partage de donnees, T1).
 */
public enum ActivityCategory {
    /** Marche, gym douce, yoga, danse. */
    SPORT_MOVEMENT,
    /** Musee, concert, cinema, club de lecture. */
    CULTURE_ARTS,
    /** Poterie, peinture, couture, jardinage. */
    CREATIVE_HOBBIES,
    /** Belote, echecs, loto, jeux de societe. */
    GAMES_ENTERTAINMENT,
    /** Repas partage, cuisine, patisserie, cafe. */
    FOOD_CONVIVIALITY,
    /** Parc, plage, pique-nique, observation de la nature. */
    OUTDOOR_NATURE,
    /** Smartphone, langues, conferences. */
    LEARNING_DIGITAL,
    /** Meditation, relaxation, prevention. */
    WELLBEING_RELAXATION,
    /** Benevolat, entraide, activites intergenerationnelles. */
    SOLIDARITY_VOLUNTEERING,
    /** Hors liste. */
    OTHER
}