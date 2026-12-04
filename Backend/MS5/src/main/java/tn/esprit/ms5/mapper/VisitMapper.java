package tn.esprit.ms5.mapper;

import org.springframework.stereotype.Component;

import tn.esprit.ms5.dto.visit.VisitCreateRequest;
import tn.esprit.ms5.dto.visit.VisitResponse;
import tn.esprit.ms5.dto.visit.VisitUpdateRequest;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.Visit;

/** Conversion manuelle Visit <-> DTO. Aucune regle metier ni horodatage ici (c'est le role du service). */
@Component
public class VisitMapper {

    public Visit toEntity(VisitCreateRequest request, Contact contact) {
        Visit visit = new Visit(contact, request.title().trim(), request.scheduledStart());
        visit.setScheduledEnd(request.scheduledEnd());
        visit.setLocation(trimToNull(request.location()));
        visit.setNotes(trimToNull(request.notes()));
        return visit;
    }

    /** Met a jour uniquement les champs editables. Ne change jamais le statut ni le contact. */
    public void updateEntity(VisitUpdateRequest request, Visit visit) {
        visit.setTitle(request.title().trim());
        visit.setScheduledStart(request.scheduledStart());
        visit.setScheduledEnd(request.scheduledEnd());
        visit.setLocation(trimToNull(request.location()));
        visit.setNotes(trimToNull(request.notes()));
    }

    /** A appeler dans une transaction : lit le contact (chargement differe). */
    public VisitResponse toResponse(Visit visit) {
        Contact contact = visit.getContact();
        return new VisitResponse(
                visit.getId(),
                contact.getId(),
                contact.getFirstName() + " " + contact.getLastName(),
                visit.getTitle(),
                visit.getScheduledStart(),
                visit.getScheduledEnd(),
                visit.getLocation(),
                visit.getStatus(),
                visit.getNotes(),
                visit.getCreatedAt(),
                visit.getUpdatedAt()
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