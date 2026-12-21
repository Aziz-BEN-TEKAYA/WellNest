package tn.esprit.ms2.dto;

import java.time.LocalDateTime;

public record SedentaryPeriodResponse(
        Long id,
        String userId,
        LocalDateTime startTime,
        LocalDateTime endTime,
        int durationMinutes
) {
}
