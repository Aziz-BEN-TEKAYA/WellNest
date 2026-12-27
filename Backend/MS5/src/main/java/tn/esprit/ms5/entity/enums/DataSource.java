package tn.esprit.ms5.entity.enums;

/** Origine d'une donnee, pour ne jamais confondre saisie reelle, derivation et donnees de demonstration. */
public enum DataSource {
    /** Saisie a la main par le retraite. */
    MANUAL,
    /** Deduite d'un evenement reel (visite terminee, plus tard participation acceptee). */
    DERIVED,
    /** Donnees de demonstration. */
    SYNTHETIC,
    /** Alerte enregistree a partir d'un evenement : ce n'est PAS un echange social reel. */
    ALERT
}
