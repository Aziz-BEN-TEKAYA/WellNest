package tn.esprit.ms6.config;

import org.junit.jupiter.api.Test;
import tn.esprit.ms6.entity.Category;
import tn.esprit.ms6.entity.Product;
import tn.esprit.ms6.enums.Obstacle;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Catalogue de demonstration : complet, coherent avec les filtres de la boutique et avec les images du front. */
class ProductDataInitializerTests {

    private static final List<String> CATEGORIES = List.of("Aides à la marche", "Fauteuils roulants et accessoires",
            "Salle de bain et toilettes", "Lits, fauteuils releveurs et assises", "Accès et escaliers",
            "Aide à la vie quotidienne", "Sécurité et prévention");

    private final List<Product> catalog = ProductDataInitializer.catalog(CATEGORIES.stream()
            .map(name -> Category.builder().name(name).build())
            .collect(Collectors.toMap(Category::getName, Function.identity())));

    @Test
    void chaqueCategorieEtChaqueObstacleOntDesEquipements() {
        assertThat(catalog).hasSize(31);
        assertThat(catalog).extracting(p -> p.getCategory().getName()).containsAll(CATEGORIES);
        for (Obstacle obstacle : Obstacle.values()) {
            assertThat(catalog).as(obstacle.name()).anyMatch(p -> p.getObstacles().contains(obstacle));
        }
        assertThat(catalog).allMatch(p -> p.getPrice().signum() > 0 && p.getStock() > 0 && p.getUsageDuration() != null);
        assertThat(catalog).extracting(Product::getName).doesNotHaveDuplicates();
    }

    @Test
    void chaqueImageExisteDansLeFront() {
        Path images = Stream.of("../../Frontend/public", "Frontend/public").map(Path::of)
                .filter(Files::isDirectory).findFirst().orElse(null);
        if (images == null) return;     // module copie seul (image Docker) : rien a comparer
        assertThat(catalog).allSatisfy(p -> assertThat(images.resolve(p.getImage())).as(p.getName()).exists());
    }

    @Test
    void lesProduitsAdaptesAuPoidsSontRenseignes() {
        Map<Boolean, Long> withLoad = catalog.stream()
                .collect(Collectors.partitioningBy(p -> p.getMaxLoadKg() != null, Collectors.counting()));
        assertThat(withLoad.get(true)).isGreaterThan(15);
        assertThat(Arrays.stream(new int[]{180, 250}))
                .allMatch(load -> catalog.stream().anyMatch(p -> p.getMaxLoadKg() != null && p.getMaxLoadKg() >= load));
    }
}
