package tn.esprit.ms3.dto;

import java.util.List;

public record ActivityClearance(String userId, String status, List<String> reasons) {
}