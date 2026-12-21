package tn.esprit.ms5.repository;

import tn.esprit.ms5.entity.enums.ParticipationOrigin;
import tn.esprit.ms5.entity.enums.ParticipationStatus;

/** Ligne du comptage groupe (une requete pour toute une liste d'activites). */
public record ParticipationCountRow(Long activityId, ParticipationStatus status,
                                    ParticipationOrigin origin, Long total) {
}