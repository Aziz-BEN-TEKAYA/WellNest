package tn.esprit.ms5.mapper;

import java.time.Instant;

import org.springframework.stereotype.Component;

import tn.esprit.ms5.dto.interaction.InteractionCreateRequest;
import tn.esprit.ms5.dto.interaction.InteractionResponse;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.Interaction;
import tn.esprit.ms5.entity.enums.DataSource;

/**
 * Conversion manuelle Interaction <-> DTO. Seule la saisie manuelle passe par le mapper ;
 * l'interaction derivee d'une visite terminee est construite par VisitService (regle metier).
 */
@Component
public class InteractionMapper {

    /** Saisie manuelle : source MANUAL, proprietaire et date d'enregistrement fournis par le service. */
    public Interaction toManualEntity(InteractionCreateRequest request, String ownerId, Contact contact,
                                      Instant createdAt) {
        return new Interaction(
                ownerId,
                contact,
                null,
                request.interactionType(),
                request.occurredAt(),
                request.durationMinutes(),
                trimToNull(request.notes()),
                DataSource.MANUAL,
                createdAt
        );
    }

    /** A appeler dans une transaction : lit le contact et la visite (chargement differe). */
    public InteractionResponse toResponse(Interaction interaction) {
        Contact contact = interaction.getContact();
        return new InteractionResponse(
                interaction.getId(),
                contact == null ? null : contact.getId(),
                contact == null ? null : contact.getFirstName() + " " + contact.getLastName(),
                interaction.getVisit() == null ? null : interaction.getVisit().getId(),
                interaction.getParticipation() == null ? null : interaction.getParticipation().getId(),
                interaction.getType(),
                interaction.getOccurredAt(),
                interaction.getDurationMinutes(),
                interaction.getNotes(),
                interaction.getSource(),
                interaction.getCreatedAt()
        );
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}