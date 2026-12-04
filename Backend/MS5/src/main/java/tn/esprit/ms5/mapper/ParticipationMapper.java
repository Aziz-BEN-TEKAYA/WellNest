package tn.esprit.ms5.mapper;

import org.springframework.stereotype.Component;

import tn.esprit.ms5.dto.participation.ParticipationResponse;
import tn.esprit.ms5.entity.Activity;
import tn.esprit.ms5.entity.Participation;

/** Conversion manuelle Participation -> DTO. A appeler dans une transaction (activite chargee en differe). */
@Component
public class ParticipationMapper {

    public ParticipationResponse toResponse(Participation participation) {
        Activity activity = participation.getActivity();
        return new ParticipationResponse(
                participation.getId(),
                activity.getId(),
                activity.getTitle(),
                activity.getStartDateTime(),
                activity.getEndDateTime(),
                activity.getLocation(),
                activity.getCity(),
                activity.getStatus(),
                activity.getOrganizerName(),
                participation.getContact() == null ? null : participation.getContact().getId(),
                participation.getParticipantName(),
                participation.getParticipantRole(),
                participation.getOrigin(),
                participation.getStatus(),
                participation.getMessage(),
                participation.getRequestedAt(),
                participation.getRespondedAt()
        );
    }
}