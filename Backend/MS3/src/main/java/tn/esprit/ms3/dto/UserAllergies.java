package tn.esprit.ms3.dto;

import java.util.List;

public record UserAllergies(String userId, List<String> allergies) {
}