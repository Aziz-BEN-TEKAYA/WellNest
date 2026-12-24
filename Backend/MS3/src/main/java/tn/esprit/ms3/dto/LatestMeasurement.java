package tn.esprit.ms3.dto;

import tn.esprit.ms3.profile.MeasurementType;

import java.time.LocalDateTime;

public record LatestMeasurement(MeasurementType type, Double value, String unit, LocalDateTime timestamp) {
}