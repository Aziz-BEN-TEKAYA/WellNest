package tn.esprit.ms5.mapper;

import org.springframework.stereotype.Component;

import tn.esprit.ms5.dto.consent.ConsentHistoryResponse;
import tn.esprit.ms5.entity.ConsentHistory;

/** Conversion manuelle de l'historique immuable vers son DTO de lecture. */
@Component
public class ConsentHistoryMapper {

    public ConsentHistoryResponse toResponse(ConsentHistory history) {
        return new ConsentHistoryResponse(
                history.getId(),
                history.getPermission().getId(),
                history.getPermission().getCategory(),
                history.getAction(),
                history.getOccurredAt(),
                history.getPerformedBy()
        );
    }
}
