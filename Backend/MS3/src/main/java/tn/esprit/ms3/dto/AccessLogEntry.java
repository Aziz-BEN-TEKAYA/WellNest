package tn.esprit.ms3.dto;

import java.time.LocalDateTime;

/** Ligne du journal « Qui a consulte mon dossier » (vue par le senior). */
public record AccessLogEntry(String actorId, String actorRoles, String resource, boolean granted, LocalDateTime accessedAt) {
}
