package tn.esprit.ms3.dto;

import jakarta.validation.constraints.NotBlank;
import tn.esprit.ms3.profile.Allergy;

public record AllergyRequest(@NotBlank String name) {

    public Allergy toEntity() {
        Allergy a = new Allergy();
        a.setName(name);
        return a;
    }
}