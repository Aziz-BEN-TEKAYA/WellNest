package tn.esprit.ms6.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tn.esprit.ms6.client.HealthClient;
import tn.esprit.ms6.client.LatestMeasurement;
import tn.esprit.ms6.dto.CompatibleProductsResponse;
import tn.esprit.ms6.dto.ProductResponse;
import tn.esprit.ms6.enums.UsageDuration;

/** S3 : le catalogue est filtré selon le poids du senior (MS3 simulé). */
class CompatibleProductServiceTests {

    private static final String USER = "6f1c2a3e-0001-4a1b-9c1d-000000000001";

    private ProductService productService;
    private HealthClient healthClient;
    private CompatibleProductService service;

    @BeforeEach
    void setUp() {
        productService = mock(ProductService.class);
        healthClient = mock(HealthClient.class);
        service = new CompatibleProductService(productService, healthClient);
        // 3 produits : limité à 80 kg, limité à 120 kg, sans charge maximale connue
        when(productService.findAll(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of(product(1L, 80), product(2L, 120), product(3L, null)));
    }

    @Test
    void poidsConnu_ecarteLesProduitsTropFaibles() {
        when(healthClient.latest(USER, "WEIGHT"))
                .thenReturn(new LatestMeasurement("WEIGHT", 82.5, "kg", "2026-12-10T08:30:00"));

        CompatibleProductsResponse response = service.findCompatible(USER);

        assertTrue(response.weightChecked());
        assertEquals(82.5, response.userWeightKg());
        // le produit limité à 80 kg disparaît ; celui à 120 kg et celui sans limite restent
        assertEquals(List.of(2L, 3L), response.products().stream().map(ProductResponse::id).toList());
    }

    @Test
    void ms3Indisponible_garderTousLesProduitsAvecMessage() {
        when(healthClient.latest(USER, "WEIGHT")).thenReturn(null); // repli : pas de poids

        CompatibleProductsResponse response = service.findCompatible(USER);

        assertFalse(response.weightChecked());
        assertNull(response.userWeightKg());
        assertEquals("Vérifiez la charge maximale", response.message());
        assertEquals(3, response.products().size());
    }

    private static ProductResponse product(Long id, Integer maxLoadKg) {
        return new ProductResponse(id, "Produit " + id, null, BigDecimal.TEN, 5,
                null, null, null, null, null, null, null, null, null,
                maxLoadKg, false, UsageDuration.BOTH, null, 1L, "Categorie", Set.of(), Set.of());
    }
}