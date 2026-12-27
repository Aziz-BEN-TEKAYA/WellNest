package tn.esprit.ms6.dto;

import java.math.BigDecimal;
import java.util.List;

import tn.esprit.ms6.enums.AutonomyNeed;

/** Kits proposés selon le besoin et le budget : une aide au choix commerciale. */
public record KitResponse(
        List<AutonomyNeed> needs,
        BigDecimal budget,
        boolean weightChecked,
        Double userWeightKg,
        List<Kit> kits,
        List<AutonomyNeed> needsWithoutProduct,
        BigDecimal minimumBudget,
        String message,
        String disclaimer
) {

    public record Kit(String level, String label, List<KitItem> items, BigDecimal total, BigDecimal remainingBudget) {
    }

    public record KitItem(Long productId, String name, BigDecimal price, Integer stock, String image,
                          List<AutonomyNeed> coveredNeeds) {
    }
}