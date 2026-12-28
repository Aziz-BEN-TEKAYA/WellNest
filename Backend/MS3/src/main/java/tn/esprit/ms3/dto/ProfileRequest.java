package tn.esprit.ms3.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tn.esprit.ms3.profile.Profile;

public record ProfileRequest(@NotBlank String userId, @Size(max = 1000) String antecedents) {

    public Profile toEntity() {
        Profile p = new Profile();
        p.setUserId(userId);
        p.setAntecedents(antecedents);
        return p;
    }
}