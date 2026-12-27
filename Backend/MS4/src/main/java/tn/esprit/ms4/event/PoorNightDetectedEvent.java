package tn.esprit.ms4.event;

import tn.esprit.ms4.entity.SleepRecord;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Message JSON publie dans {@link KafkaTopics#SLEEP_POOR_NIGHT_DETECTED}.
 * Les noms des champs sont un contrat avec MS2 et MS5 : ne pas les renommer.
 * Les notes personnelles du senior ne sont volontairement pas transmises.
 */
public record PoorNightDetectedEvent(
        String eventId,
        Instant occurredAt,
        String userId,
        Long sleepRecordId,
        LocalDate sleepDate,
        Integer sleepQuality,
        Integer nightWakings,
        Integer durationMinutes
) {

    public static PoorNightDetectedEvent from(SleepRecord night, Instant occurredAt) {
        return new PoorNightDetectedEvent(
                UUID.randomUUID().toString(),   // permet aux consommateurs d'ignorer un doublon
                occurredAt,
                night.getUserId(),
                night.getId(),
                night.getSleepDate(),
                night.getSleepQuality(),
                night.getNightWakings(),
                night.getDurationMinutes());
    }
}
