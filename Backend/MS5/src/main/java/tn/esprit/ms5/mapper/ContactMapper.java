package tn.esprit.ms5.mapper;

import org.springframework.stereotype.Component;

import tn.esprit.ms5.dto.contact.ContactCreateRequest;
import tn.esprit.ms5.dto.contact.ContactResponse;
import tn.esprit.ms5.dto.contact.ContactUpdateRequest;
import tn.esprit.ms5.entity.Contact;

/** Conversion manuelle entre Contact et ses DTO. Aucune regle d'autorisation ou d'horodatage ici. */
@Component
public class ContactMapper {

    /** ownerId et ownerName sont fournis par le service depuis CurrentUserProvider. */
    public Contact toEntity(ContactCreateRequest request, String ownerId, String ownerName) {
        Contact contact = new Contact(
                ownerId,
                ownerName,
                request.firstName().trim(),
                request.lastName().trim(),
                request.contactType()
        );
        contact.setRelationLabel(trimToNull(request.relationLabel()));
        contact.setCaregiver(request.caregiver());
        contact.setPhone(trimToNull(request.phone()));
        contact.setEmail(trimToNull(request.email()));
        return contact;
    }

    /** Met a jour uniquement les champs editables. Ne reactive jamais un contact. */
    public void updateEntity(ContactUpdateRequest request, Contact contact) {
        contact.setFirstName(request.firstName().trim());
        contact.setLastName(request.lastName().trim());
        contact.setRelationLabel(trimToNull(request.relationLabel()));
        contact.setContactType(request.contactType());
        contact.setCaregiver(request.caregiver());
        contact.setPhone(trimToNull(request.phone()));
        contact.setEmail(trimToNull(request.email()));
    }

    public ContactResponse toResponse(Contact contact) {
        return new ContactResponse(
                contact.getId(),
                contact.getOwnerId(),
                contact.getOwnerName(),
                contact.getFirstName(),
                contact.getLastName(),
                contact.getRelationLabel(),
                contact.getContactType(),
                contact.isCaregiver(),
                contact.getPhone(),
                contact.getEmail(),
                contact.getLinkedUserId(),
                contact.isActive(),
                contact.getCreatedAt(),
                contact.getUpdatedAt()
        );
    }

    private static String trimToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }
}
