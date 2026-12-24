package tn.esprit.ms3.event;

import java.time.Instant;
import java.time.LocalDateTime;

public record MeasurementToWatchEvent(
        String eventId,
        Instant occurredAt,
        String userId,
        Long measurementId,
        String type,
        String name,
        Double value,
        String unit,
        LocalDateTime measuredAt) {
}