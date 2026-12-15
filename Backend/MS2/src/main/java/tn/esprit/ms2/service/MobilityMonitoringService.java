package tn.esprit.ms2.service;

import java.time.LocalDate;

/** Traitements automatiques lances par les taches planifiees (package scheduler). */
public interface MobilityMonitoringService {

    /**
     * Compare la journee de chaque senior a sa reference (mediane des 28 jours precedents)
     * et leve les alertes de mobilite. Retourne le nombre d'alertes creees.
     */
    int detectMobilityDrops(LocalDate day);

    /**
     * Complete l'heure de fin des seances et periodes sedentaires saisies avec une simple duree.
     * Retourne le nombre d'enregistrements completes.
     */
    int completeMissingEndTimes();
}
