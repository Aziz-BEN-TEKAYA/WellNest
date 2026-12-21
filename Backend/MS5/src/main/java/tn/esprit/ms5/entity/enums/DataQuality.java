package tn.esprit.ms5.entity.enums;

/** Fiabilite de la comparaison, d'apres les enregistrements reellement presents. */
public enum DataQuality {
    /** Au moins une interaction enregistree dans chacune des 3 tranches de 30 jours de reference. */
    COMPLETE,
    /** Historique present mais pas dans les 3 tranches. */
    PARTIAL,
    /** Aucune interaction dans l'historique : pas de comparaison possible. */
    INSUFFICIENT
}