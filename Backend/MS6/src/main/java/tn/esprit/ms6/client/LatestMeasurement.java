package tn.esprit.ms6.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Dernière mesure d'un type, renvoyée par MS3 (ex. WEIGHT : 82.5 kg). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LatestMeasurement(String type, Double value, String unit, String timestamp) {
}