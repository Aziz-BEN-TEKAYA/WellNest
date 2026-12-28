package tn.esprit.ms3.dto;

import jakarta.validation.constraints.NotBlank;
import tn.esprit.ms3.profile.Treatment;

import java.time.LocalDate;

public record TreatmentRequest(@NotBlank String name, String dosage, LocalDate startDate, LocalDate endDate) {

    public Treatment toEntity() {
        Treatment t = new Treatment();
        t.setName(name);
        t.setDosage(dosage);
        t.setStartDate(startDate);
        t.setEndDate(endDate);
        return t;
    }
}