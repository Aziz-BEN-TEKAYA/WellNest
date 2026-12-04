package tn.esprit.ms5.entity.enums;

/** Cycle de vie d'une visite. Une visite passee n'est JAMAIS marquee COMPLETED automatiquement. */
public enum VisitStatus {
    PLANNED,
    COMPLETED,
    CANCELLED
}