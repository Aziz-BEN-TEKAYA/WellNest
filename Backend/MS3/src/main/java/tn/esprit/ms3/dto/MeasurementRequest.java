package tn.esprit.ms3.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.ms3.profile.Measurement;
import tn.esprit.ms3.profile.MeasurementType;

import java.time.LocalDateTime;

public record MeasurementRequest(String name, @NotNull MeasurementType type, @NotNull Double value,
                                 String unit, LocalDateTime timestamp, String source, String quality) {

    public Measurement toEntity() {
        Measurement m = new Measurement();
        m.setName(name);
        m.setType(type);
        m.setValue(value);
        m.setUnit(unit);
        m.setTimestamp(timestamp);
        m.setSource(source);
        m.setQuality(quality);
        return m;
    }
}