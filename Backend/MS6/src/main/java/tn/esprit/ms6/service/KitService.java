package tn.esprit.ms6.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import tn.esprit.ms6.dto.CompatibleProductsResponse;
import tn.esprit.ms6.dto.KitResponse;
import tn.esprit.ms6.dto.KitResponse.Kit;
import tn.esprit.ms6.dto.KitResponse.KitItem;
import tn.esprit.ms6.dto.ProductResponse;
import tn.esprit.ms6.enums.AutonomyNeed;
import tn.esprit.ms6.enums.UsageDuration;
import tn.esprit.ms6.exception.BadRequestException;

/**
 * Kit selon le besoin et le budget : trois gammes de prix (Essentiel, Confort, Complet).
 * Méthode simple : un produit par besoin, choisi dans la liste triée par prix.
 */
@Service
@RequiredArgsConstructor
public class KitService {

    static final int MAX_NEEDS = 3;
    private static final String DISCLAIMER = "Aide au choix commercial : ce n'est pas une recommandation médicale.";
    private static final Comparator<ProductResponse> BY_PRICE_THEN_NEWEST =
            Comparator.comparing(ProductResponse::price)
                    .thenComparing(ProductResponse::createdAt, Comparator.nullsLast(Comparator.reverseOrder()));

    private final ProductService productService;
    private final CompatibleProductService compatibleProductService;

    public KitResponse compose(List<AutonomyNeed> requested, BigDecimal budget, UsageDuration duration, String userId) {
        List<AutonomyNeed> needs = requested == null ? List.of() : requested.stream().distinct().toList();
        if (needs.isEmpty() || needs.size() > MAX_NEEDS) {
            throw new BadRequestException("Choisissez entre 1 et " + MAX_NEEDS + " besoins");
        }
        if (budget == null || budget.signum() <= 0) {
            throw new BadRequestException("Le budget doit être supérieur à 0");
        }

        // 1. Produits candidats (le poids du senior est pris en compte si userId est fourni)
        boolean weightAsked = userId != null && !userId.isBlank();
        boolean weightChecked = false;
        Double weight = null;
        List<ProductResponse> source;
        if (weightAsked) {
            CompatibleProductsResponse compatible = compatibleProductService.findCompatible(userId);
            source = compatible.products();
            weightChecked = compatible.weightChecked();
            weight = compatible.userWeightKg();
        } else {
            source = productService.findAll(null, null, null, null, null, null, null, null, null);
        }
        List<ProductResponse> candidates = source.stream()
                .filter(p -> p.stock() != null && p.stock() > 0)
                .filter(p -> duration == null || duration == UsageDuration.BOTH
                        || p.usageDuration() == UsageDuration.BOTH || p.usageDuration() == duration)
                .toList();

        // 2. Pour chaque besoin : les candidats triés du moins cher au plus cher
        Map<AutonomyNeed, List<ProductResponse>> byNeed = new LinkedHashMap<>();
        List<AutonomyNeed> missing = new ArrayList<>();
        for (AutonomyNeed need : needs) {
            List<ProductResponse> list = candidates.stream()
                    .filter(p -> p.needs() != null && p.needs().contains(need))
                    .sorted(BY_PRICE_THEN_NEWEST)
                    .toList();
            if (list.isEmpty()) {
                missing.add(need);
            } else {
                byNeed.put(need, list);
            }
        }
        if (byNeed.isEmpty()) {
            return new KitResponse(needs, budget, weightChecked, weight, List.of(), missing, null,
                    "Aucun équipement disponible pour ces besoins.", DISCLAIMER);
        }

        // 3. Trois niveaux : le moins cher, celui du milieu, le plus cher de chaque besoin
        Kit essential = build("ESSENTIAL", "Essentiel", byNeed, list -> 0, budget);
        Kit comfort = build("COMFORT", "Confort", byNeed, list -> (list.size() - 1) / 2, budget);
        Kit complete = build("COMPLETE", "Complet", byNeed, list -> list.size() - 1, budget);

        // 4. On garde les kits qui tiennent dans le budget, sans doublon
        List<Kit> kits = new ArrayList<>();
        Set<Set<Long>> seen = new HashSet<>();
        for (Kit kit : List.of(essential, comfort, complete)) {
            Set<Long> ids = kit.items().stream().map(KitItem::productId).collect(Collectors.toSet());
            if (kit.total().compareTo(budget) <= 0 && seen.add(ids)) {
                kits.add(kit);
            }
        }

        // 5. Message pour l'utilisateur
        List<String> notes = new ArrayList<>();
        BigDecimal minimumBudget = null;
        if (kits.isEmpty()) {
            minimumBudget = essential.total();
            notes.add("Budget insuffisant : il faut au moins " + minimumBudget.toPlainString()
                    + " TND pour couvrir ces besoins.");
        }
        if (!missing.isEmpty()) {
            notes.add("Aucun équipement disponible pour : " + missing + ".");
        }
        if (weightAsked && !weightChecked) {
            notes.add("Vérifiez la charge maximale de chaque équipement.");
        }
        String message = notes.isEmpty() ? null : String.join(" ", notes);
        return new KitResponse(needs, budget, weightChecked, weight, kits, missing, minimumBudget, message, DISCLAIMER);
    }

    /** Construit un kit : un produit par besoin (choisi par `chooser`), un produit commun n'est compté qu'une fois. */
    private Kit build(String level, String label, Map<AutonomyNeed, List<ProductResponse>> byNeed,
                      ToIntFunction<List<ProductResponse>> chooser, BigDecimal budget) {
        Map<Long, ProductResponse> chosen = new LinkedHashMap<>();
        Map<Long, List<AutonomyNeed>> coveredBy = new LinkedHashMap<>();
        byNeed.forEach((need, list) -> {
            ProductResponse product = list.get(chooser.applyAsInt(list));
            chosen.putIfAbsent(product.id(), product);
            coveredBy.computeIfAbsent(product.id(), id -> new ArrayList<>()).add(need);
        });
        List<KitItem> items = chosen.values().stream()
                .map(p -> new KitItem(p.id(), p.name(), p.price(), p.stock(), p.image(), coveredBy.get(p.id())))
                .toList();
        BigDecimal total = items.stream().map(KitItem::price).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Kit(level, label, items, total, budget.subtract(total));
    }
}