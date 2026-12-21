package tn.esprit.ms5.entity.enums;

/**
 * Forme d'un echange social. Valeurs de T2 conservees (IN_PERSON historique inclus) ;
 * ACTIVITY (T5) = participation a une activite sociale. Evolution strictement additive.
 */
public enum InteractionType {
    IN_PERSON,
    PHONE_CALL,
    VIDEO_CALL,
    ACTIVITY
}