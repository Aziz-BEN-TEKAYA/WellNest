package tn.esprit.ms5.dto.permission;

import java.time.Instant;

import tn.esprit.ms5.entity.enums.DataCategory;

/** Representation de lecture d'une permission, sans exposer Contact ni SharingPermission. */
public record SharingPermissionResponse(
        Long id,
        Long contactId,
        DataCategory category,
        boolean granted,
        Instant grantedAt,
        Instant revokedAt,
        Instant updatedAt
) {
}
