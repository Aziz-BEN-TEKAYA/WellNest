package tn.esprit.ms5.dto.consent;

import java.time.Instant;

import tn.esprit.ms5.entity.enums.ConsentAction;
import tn.esprit.ms5.entity.enums.DataCategory;


/** Historique en lecture seule. Aucune propriete de modification n'est exposee. */
public record ConsentHistoryResponse(
        Long id,
        Long permissionId,
        DataCategory category,
        ConsentAction action,
        Instant occurredAt,
        String performedBy
) {
}