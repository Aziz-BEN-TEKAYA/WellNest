package tn.esprit.ms5.entity.enums;

/**
 * Cycle de vie d'une activite. Une activite passee reste SCHEDULED tant que la cloture
 * automatique (T5) ne l'a pas passee en COMPLETED. Jamais de suppression physique.
 */
public enum ActivityStatus {
    SCHEDULED,
    COMPLETED,
    CANCELLED
}