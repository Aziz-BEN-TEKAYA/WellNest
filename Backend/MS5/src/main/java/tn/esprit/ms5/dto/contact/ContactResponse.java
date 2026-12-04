package tn.esprit.ms5.dto.contact;

import java.time.Instant;

import tn.esprit.ms5.entity.enums.ContactType;

/** Representation publique d'un contact : ne contient aucune entite JPA. */
public record ContactResponse(
        Long id,
        String ownerId,
        String ownerName,
        String firstName,
        String lastName,
        String relationLabel,
        ContactType contactType,
        boolean caregiver,
        String phone,
        String email,
        String linkedUserId,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
