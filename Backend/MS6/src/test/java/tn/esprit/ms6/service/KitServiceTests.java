package tn.esprit.ms6.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tn.esprit.ms6.dto.KitResponse;
import tn.esprit.ms6.dto.KitResponse.Kit;
import tn.esprit.ms6.dto.ProductResponse;
import tn.esprit.ms6.enums.AutonomyNeed;
import tn.esprit.ms6.enums.UsageDuration;
import tn.esprit.ms6.exception.BadRequestException;

/** Kit besoin + budget : niveaux, budget, produit commun, rupture de stock. */
class KitServiceTests {

    private static final Set<AutonomyNeed> WALK = Set.of(AutonomyNeed.WALKING_AID);
    private static final Set<AutonomyNeed> BALANCE = Set.of(AutonomyNeed.BALANCE_FALL_PREVENTION);
    private static final List<AutonomyNeed> TWO_NEEDS =
            List.of(AutonomyNeed.WALKING_AID, AutonomyNeed.BALANCE_FALL_PREVENTION);

    private ProductService productService;
    private KitService service;

    @BeforeEach
    void setUp() {
        productService = mock(ProductService.class);
        service = new KitService(productService, mock(CompatibleProductService.class));
        catalog(List.of(
                product(1, "Canne simple", "35", WALK, 10),
                product(2, "Déambulateur 4 roues", "120", WALK, 6),
                product(3, "Déambulateur renforcé", "199", WALK, 3),
                product(4, "Tapis antidérapant", "40", BALANCE, 15),
                product(5, "Barre d'appui", "60", BALANCE, 8),
                product(6, "Siège de douche", "90", BALANCE, 4)));
    }

    @Test
    void budgetLarge_proposeLesTroisNiveaux() {
        KitResponse r = service.compose(TWO_NEEDS, new BigDecimal("300"), null, null);

        assertEquals(List.of("ESSENTIAL", "COMFORT", "COMPLETE"), r.kits().stream().map(Kit::level).toList());
        assertEquals(List.of(75, 180, 289), r.kits().stream().map(k -> k.total().intValue()).toList());
    }

    @Test
    void budgetMoyen_ecarteLeNiveauComplet() {
        KitResponse r = service.compose(TWO_NEEDS, new BigDecimal("200"), null, null);

        assertEquals(List.of("ESSENTIAL", "COMFORT"), r.kits().stream().map(Kit::level).toList());
    }

    @Test
    void budgetTropBas_indiqueLeBudgetMinimum() {
        KitResponse r = service.compose(TWO_NEEDS, new BigDecimal("50"), null, null);

        assertTrue(r.kits().isEmpty());
        assertEquals(75, r.minimumBudget().intValue());
        assertTrue(r.message().contains("Budget insuffisant"));
    }

    @Test
    void besoinSansProduit_estSignale() {
        KitResponse r = service.compose(List.of(AutonomyNeed.WALKING_AID, AutonomyNeed.VISION),
                new BigDecimal("300"), null, null);

        assertEquals(List.of(AutonomyNeed.VISION), r.needsWithoutProduct());
        assertTrue(!r.kits().isEmpty());
    }

    @Test
    void produitCommunADeuxBesoins_compteUneSeuleFois() {
        catalog(List.of(
                product(7, "Aide polyvalente", "30", Set.of(AutonomyNeed.WALKING_AID, AutonomyNeed.BALANCE_FALL_PREVENTION), 5),
                product(1, "Canne simple", "35", WALK, 10),
                product(4, "Tapis antidérapant", "40", BALANCE, 15)));

        Kit essential = service.compose(TWO_NEEDS, new BigDecimal("300"), null, null).kits().get(0);

        assertEquals(1, essential.items().size());
        assertEquals(30, essential.total().intValue());
        assertEquals(2, essential.items().get(0).coveredNeeds().size());
    }

    @Test
    void produitEnRupture_estIgnore() {
        catalog(List.of(
                product(8, "Canne en rupture", "10", WALK, 0),
                product(1, "Canne simple", "35", WALK, 10)));

        KitResponse r = service.compose(List.of(AutonomyNeed.WALKING_AID), new BigDecimal("100"), null, null);

        assertEquals("Canne simple", r.kits().get(0).items().get(0).name());
    }

    @Test
    void plusDeTroisBesoins_estRefuse() {
        List<AutonomyNeed> four = List.of(AutonomyNeed.WALKING_AID, AutonomyNeed.WHEELCHAIR,
                AutonomyNeed.BALANCE_FALL_PREVENTION, AutonomyNeed.VISION);

        assertThrows(BadRequestException.class, () -> service.compose(four, BigDecimal.TEN, null, null));
    }

    private void catalog(List<ProductResponse> products) {
        when(productService.findAll(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(products);
    }

    private static ProductResponse product(long id, String name, String price, Set<AutonomyNeed> needs, int stock) {
        return new ProductResponse(id, name, null, new BigDecimal(price), stock,
                null, null, null, null, null, null, null, null, null, null,
                false, UsageDuration.BOTH, null, 1L, "Catégorie", Set.of(), needs);
    }
}