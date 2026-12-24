package tn.esprit.ms6.service;

import java.util.List;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import tn.esprit.ms6.client.HealthClient;
import tn.esprit.ms6.client.LatestMeasurement;
import tn.esprit.ms6.dto.CompatibleProductsResponse;
import tn.esprit.ms6.dto.ProductResponse;

/**
 * S3 : équipements compatibles avec le poids du senior.
 * Le poids vient de MS3 (appel Feign avec circuit breaker). Pas de poids connu ou MS3
 * indisponible : on garde tous les produits et on invite à vérifier la charge maximale.
 */
@Service
@RequiredArgsConstructor
public class CompatibleProductService {

    private static final String WEIGHT = "WEIGHT";
    private static final String MESSAGE_NOT_CHECKED = "Vérifiez la charge maximale";

    private final ProductService productService;
    private final HealthClient healthClient;

    public CompatibleProductsResponse findCompatible(String userId) {
        List<ProductResponse> all = productService.findAll(null, null, null, null, null, null, null, null, null);

        LatestMeasurement weight = healthClient.latest(userId, WEIGHT);
        if (weight == null || weight.value() == null) {
            return new CompatibleProductsResponse(false, null, MESSAGE_NOT_CHECKED, all);
        }

        double userWeight = weight.value();
        // On écarte les produits dont la charge maximale est inférieure au poids ; sans charge connue, on garde.
        List<ProductResponse> compatible = all.stream()
                .filter(p -> p.maxLoadKg() == null || p.maxLoadKg() >= userWeight)
                .toList();
        return new CompatibleProductsResponse(true, userWeight, null, compatible);
    }
}