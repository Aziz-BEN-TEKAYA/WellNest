package tn.esprit.ms5.dto.interaction;

import java.time.Instant;
import java.time.LocalDateTime;

import tn.esprit.ms5.entity.enums.DataSource;
import tn.esprit.ms5.entity.enums.InteractionType;

/** Representation publique d'une interaction. visitId est renseigne si elle derive d'une visite terminee. */
public record InteractionResponse(
        Long id,
        Long contactId,
        String contactName,
        Long visitId,
        Long participationId,
        InteractionType interactionType,
        LocalDateTime occurredAt,
        Integer durationMinutes,
        String notes,
        DataSource source,
        Instant createdAt
) {
}