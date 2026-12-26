package tn.esprit.ms6.dto;

import java.util.List;

/**
 * Catalogue filtré selon le poids du senior (donnée de MS3).
 * weightChecked = false : poids inconnu ou MS3 indisponible, aucun produit n'est écarté
 * et le message invite à vérifier la charge maximale.
 */
public record CompatibleProductsResponse(
        boolean weightChecked,
        Double userWeightKg,
        String message,
        List<ProductResponse> products
) {
}