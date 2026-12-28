package tn.esprit.ms6.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms6.entity.Category;
import tn.esprit.ms6.entity.Product;
import tn.esprit.ms6.enums.AutonomyNeed;
import tn.esprit.ms6.enums.Obstacle;
import tn.esprit.ms6.enums.UsageDuration;
import tn.esprit.ms6.repository.CategoryRepository;
import tn.esprit.ms6.repository.ProductRepository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static tn.esprit.ms6.enums.AutonomyNeed.*;
import static tn.esprit.ms6.enums.Obstacle.*;
import static tn.esprit.ms6.enums.UsageDuration.*;

/**
 * Catalogue de demonstration, insere au premier lancement si la table des produits est vide
 * (apres les categories). Les images sont celles du front (public/assets/products).
 * Un catalogue deja saisi dans l'espace administrateur n'est jamais modifie.
 */
@Component
@Order(2)
@RequiredArgsConstructor
public class ProductDataInitializer implements CommandLineRunner {

    static final String MARCHE = "Aides à la marche";
    static final String FAUTEUILS = "Fauteuils roulants et accessoires";
    static final String BAIN = "Salle de bain et toilettes";
    static final String LITS = "Lits, fauteuils releveurs et assises";
    static final String ACCES = "Accès et escaliers";
    static final String QUOTIDIEN = "Aide à la vie quotidienne";
    static final String SECURITE = "Sécurité et prévention";

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (productRepository.count() > 0) {
            return;
        }
        Map<String, Category> categories = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(Category::getName, Function.identity()));
        if (!categories.keySet().containsAll(List.of(MARCHE, FAUTEUILS, BAIN, LITS, ACCES, QUOTIDIEN, SECURITE))) {
            return;     // categories renommees par un administrateur : on ne devine pas
        }
        productRepository.saveAll(catalog(categories));
    }

    static List<Product> catalog(Map<String, Category> c) {
        List<Product> p = new ArrayList<>();
        // ----- Aides a la marche -----
        p.add(item(c.get(MARCHE), "Canne simple réglable", "canne-simple",
                "Canne en aluminium réglable en hauteur, poignée confortable et embout antidérapant.",
                "39.900", 40, "0.40", 100, "Aluminium", 12, BOTH, Set.of(), Set.of(WALKING_AID)).build());
        p.add(item(c.get(MARCHE), "Canne tripode", "canne-tripode",
                "Trois pieds pour une meilleure stabilité ; tient debout seule quand on la lâche.",
                "59.900", 25, "0.80", 110, "Aluminium", 12, LONG_TERM, Set.of(), Set.of(WALKING_AID, BALANCE_FALL_PREVENTION)).build());
        p.add(item(c.get(MARCHE), "Canne anglaise", "canne-anglaise",
                "Appui sur l'avant-bras, idéale après une opération ou une entorse.",
                "45.000", 30, "0.60", 120, "Aluminium", 12, TEMPORARY, Set.of(), Set.of(WALKING_AID)).build());
        p.add(item(c.get(MARCHE), "Déambulateur 4 roues avec siège", "deambulateur-4-roues",
                "Rollator pliable avec freins, panier et siège pour se reposer pendant la promenade.",
                "349.000", 12, "7.50", 130, "Acier", 24, LONG_TERM, Set.of(NARROW_DOOR), Set.of(WALKING_AID, BALANCE_FALL_PREVENTION))
                .widthCm(dec("60")).foldedWidthCm(dec("28")).minimumDoorWidthCm(dec("65")).build());
        p.add(item(c.get(MARCHE), "Déambulateur renforcé", "deambulateur-renforce",
                "Cadre renforcé pour les personnes fortes, sans roues pour plus de sécurité.",
                "289.000", 8, "4.20", 180, "Acier", 24, LONG_TERM, Set.of(), Set.of(WALKING_AID, BALANCE_FALL_PREVENTION))
                .widthCm(dec("62")).minimumDoorWidthCm(dec("70")).build());
        // ----- Fauteuils roulants et accessoires -----
        p.add(item(c.get(FAUTEUILS), "Fauteuil roulant manuel pliable", "fauteuil-roulant-manuel",
                "Fauteuil léger, pliable, accoudoirs relevables et repose-pieds amovibles.",
                "890.000", 6, "15.00", 120, "Aluminium", 24, BOTH, Set.of(NARROW_DOOR), Set.of(WHEELCHAIR))
                .widthCm(dec("64")).foldedWidthCm(dec("30")).minimumDoorWidthCm(dec("70")).build());
        p.add(item(c.get(FAUTEUILS), "Coussin pour fauteuil roulant", "coussin-pour-fauteuil-roulant",
                "Coussin à mémoire de forme qui répartit le poids et prévient les escarres.",
                "129.000", 20, "1.20", 150, "Mousse à mémoire de forme", 12, LONG_TERM, Set.of(), Set.of(WHEELCHAIR)).build());
        p.add(item(c.get(FAUTEUILS), "Repose-pieds pour fauteuil roulant", "repose-pieds-pour-fauteuil-roulant",
                "Repose-pieds réglable et amovible, compatible avec la plupart des fauteuils.",
                "75.000", 15, "1.50", null, "Aluminium", 12, LONG_TERM, Set.of(), Set.of(WHEELCHAIR)).build());
        // ----- Salle de bain et toilettes -----
        p.add(item(c.get(BAIN), "Barre d'appui murale", "barre-appui",
                "Barre de 40 cm à fixer au mur, prise antidérapante, pour se relever en sécurité.",
                "49.900", 50, "0.70", 120, "Acier inoxydable", 24, LONG_TERM, Set.of(BATHROOM_TOILET, SIT_STAND), Set.of(BALANCE_FALL_PREVENTION))
                .installationRequired(true).build());
        p.add(item(c.get(BAIN), "Siège de douche", "siege-douche",
                "Tabouret réglable en hauteur avec pieds antidérapants, pour se laver assis.",
                "119.000", 18, "2.50", 130, "Aluminium et plastique", 12, BOTH, Set.of(BATHROOM_TOILET, SLIPPERY_FLOOR), Set.of(BALANCE_FALL_PREVENTION)).build());
        p.add(item(c.get(BAIN), "Rehausseur de toilettes avec accoudoirs", "rehausseur-de-toilettes-avec-accoudoirs",
                "Surélève l'assise de 10 cm ; les accoudoirs aident à s'asseoir et à se relever.",
                "139.000", 14, "2.20", 140, "Polypropylène", 12, BOTH, Set.of(BATHROOM_TOILET, SIT_STAND), Set.of(BALANCE_FALL_PREVENTION)).build());
        p.add(item(c.get(BAIN), "Cadre de sécurité pour toilettes", "cadre-de-securite-pour-toilettes",
                "Cadre autoportant à poser autour des toilettes, sans perçage.",
                "99.000", 10, "4.00", 120, "Acier", 12, LONG_TERM, Set.of(BATHROOM_TOILET, SIT_STAND), Set.of(BALANCE_FALL_PREVENTION)).build());
        p.add(item(c.get(BAIN), "Tapis antidérapant de douche", "Tapis antidérapant",
                "Tapis à ventouses pour la douche ou la baignoire, lavable en machine.",
                "29.900", 60, "0.50", null, "Caoutchouc", 6, LONG_TERM, Set.of(SLIPPERY_FLOOR, BATHROOM_TOILET), Set.of(BALANCE_FALL_PREVENTION)).build());
        p.add(item(c.get(BAIN), "Marchepied de baignoire", "marchepied-de-baignoire",
                "Marche antidérapante pour entrer et sortir de la baignoire plus facilement.",
                "69.000", 12, "1.80", 150, "Plastique renforcé", 12, LONG_TERM, Set.of(BATHROOM_TOILET, SLIPPERY_FLOOR), Set.of(BALANCE_FALL_PREVENTION)).build());
        p.add(item(c.get(BAIN), "Éponge de bain à long manche", "eponge-de-bain-a-long-manche",
                "Manche courbé de 60 cm pour se laver le dos et les pieds sans se pencher.",
                "19.900", 45, "0.20", null, "Plastique", 6, LONG_TERM, Set.of(REACHING_OBJECTS, BATHROOM_TOILET), Set.of(GRIP_DEXTERITY)).build());
        // ----- Lits, fauteuils releveurs et assises -----
        p.add(item(c.get(LITS), "Fauteuil releveur électrique", "fauteuil-releveur-electrique",
                "Une télécommande incline le fauteuil vers l'avant pour aider à se lever.",
                "1490.000", 4, "45.00", 150, "Tissu et acier", 24, LONG_TERM, Set.of(SIT_STAND), Set.of(BALANCE_FALL_PREVENTION))
                .widthCm(dec("80")).minimumDoorWidthCm(dec("85")).build());
        p.add(item(c.get(LITS), "Lit électrique réglable", "lit-electrique-reglable",
                "Relève-buste et relève-jambes électriques, hauteur réglable pour se lever sans effort.",
                "2490.000", 3, "75.00", 160, "Acier", 24, LONG_TERM, Set.of(SIT_STAND), Set.of(BALANCE_FALL_PREVENTION))
                .widthCm(dec("100")).minimumDoorWidthCm(dec("80")).installationRequired(true).build());
        p.add(item(c.get(LITS), "Barre de lit de maintien", "barre-de-lit-de-maintien",
                "Se glisse sous le matelas : une poignée pour se redresser et sortir du lit.",
                "89.000", 16, "3.00", 120, "Acier", 12, BOTH, Set.of(SIT_STAND), Set.of(BALANCE_FALL_PREVENTION)).build());
        p.add(item(c.get(LITS), "Dossier de lit réglable", "dossier-de-lit-reglable",
                "Dossier inclinable à poser sur le lit pour lire ou manger assis.",
                "79.000", 14, "2.00", null, "Acier et tissu", 12, BOTH, Set.of(SIT_STAND), Set.of()).build());
        p.add(item(c.get(LITS), "Coussin ergonomique d'assise", "coussin-ergonomique-d-assise",
                "Coussin en mousse qui soulage le dos et le coccyx sur une chaise ou en voiture.",
                "59.000", 30, "0.80", 130, "Mousse à mémoire de forme", 12, LONG_TERM, Set.of(SIT_STAND), Set.of()).build());
        // ----- Acces et escaliers -----
        p.add(item(c.get(ACCES), "Rampe de seuil portable", "rampe-de-seuil-portable",
                "Rampe antidérapante pour franchir une marche ou un seuil de porte en fauteuil ou en déambulateur.",
                "179.000", 9, "3.50", 250, "Aluminium", 24, BOTH, Set.of(STAIRS, NARROW_DOOR), Set.of(WHEELCHAIR, WALKING_AID)).build());
        // ----- Aide a la vie quotidienne -----
        p.add(item(c.get(QUOTIDIEN), "Pince de préhension rotative", "pince-de-prehension-rotative",
                "Attrape les objets au sol ou en hauteur sans se baisser ; tête pivotante.",
                "34.900", 50, "0.25", null, "Aluminium", 6, LONG_TERM, Set.of(REACHING_OBJECTS), Set.of(GRIP_DEXTERITY, BALANCE_FALL_PREVENTION)).build());
        p.add(item(c.get(QUOTIDIEN), "Aide à boutonner les vêtements", "aide-a-boutonner-les-vetements",
                "Crochet pour fermer les boutons et les fermetures éclair d'une seule main.",
                "14.900", 40, "0.05", null, "Acier et plastique", 6, LONG_TERM, Set.of(), Set.of(GRIP_DEXTERITY)).build());
        p.add(item(c.get(QUOTIDIEN), "Cuillère ergonomique", "cuillere-ergonomique",
                "Manche épais et coudé, facile à tenir même avec des mains raides.",
                "16.900", 40, "0.08", null, "Inox et silicone", 6, LONG_TERM, Set.of(), Set.of(GRIP_DEXTERITY)).build());
        p.add(item(c.get(QUOTIDIEN), "Assiette ergonomique à rebord", "assiette-ergonomique-a-rebord",
                "Rebord haut et fond antidérapant pour manger seul sans renverser.",
                "24.900", 35, "0.30", null, "Plastique sans BPA", 6, LONG_TERM, Set.of(), Set.of(GRIP_DEXTERITY)).build());
        p.add(item(c.get(QUOTIDIEN), "Tasse ergonomique à deux anses", "tasse-ergonomique-a-deux-anses",
                "Deux anses et un couvercle à bec pour boire sans renverser.",
                "19.900", 35, "0.15", null, "Plastique sans BPA", 6, LONG_TERM, Set.of(), Set.of(GRIP_DEXTERITY)).build());
        p.add(item(c.get(QUOTIDIEN), "Ouvre-bocal électrique", "ouvre-bocal-electrique",
                "Ouvre les bocaux d'un simple appui, sans forcer sur les poignets.",
                "49.900", 20, "0.60", null, "Plastique", 12, LONG_TERM, Set.of(), Set.of(GRIP_DEXTERITY)).build());
        p.add(item(c.get(QUOTIDIEN), "Ouvre-boîte électrique", "ouvre-boite-electrique",
                "Se pose sur la boîte et l'ouvre tout seul, bords sans coupure.",
                "45.000", 20, "0.40", null, "Plastique", 12, LONG_TERM, Set.of(), Set.of(GRIP_DEXTERITY)).build());
        p.add(item(c.get(QUOTIDIEN), "Loupe lumineuse LED", "loupe-lumineuse-led",
                "Loupe grossissante x3 avec éclairage, pour lire les notices et les étiquettes.",
                "39.900", 25, "0.20", null, "Verre et plastique", 12, LONG_TERM, Set.of(), Set.of(VISION)).build());
        // ----- Securite et prevention -----
        p.add(item(c.get(SECURITE), "Bouton d'appel d'urgence", "bouton-d-appel-d-urgence",
                "Médaillon étanche : un appui prévient un proche en cas de chute ou de malaise.",
                "199.000", 15, "0.05", null, "Plastique étanche", 24, LONG_TERM, Set.of(), Set.of(BALANCE_FALL_PREVENTION, HEARING)).build());
        p.add(item(c.get(SECURITE), "Veilleuse à détecteur de mouvement", "veilleuse-a-detecteur-de-mouvement",
                "S'allume toute seule la nuit pour éviter les chutes entre le lit et les toilettes.",
                "29.900", 40, "0.10", null, "Plastique", 12, LONG_TERM, Set.of(SLIPPERY_FLOOR), Set.of(VISION, BALANCE_FALL_PREVENTION)).build());
        return p;
    }

    /** Produit de base ; les dimensions s'ajoutent sur le builder avant build(). */
    private static Product.ProductBuilder item(Category category, String name, String image, String description,
                                                  String price, int stock, String weightKg, Integer maxLoadKg,
                                                  String material, int warrantyMonths, UsageDuration usage,
                                                  Set<Obstacle> obstacles, Set<AutonomyNeed> needs) {
        return Product.builder()
                .category(category).name(name).description(description)
                .image("assets/products/" + image + ".jpg")
                .price(dec(price)).stock(stock).weightKg(dec(weightKg)).maxLoadKg(maxLoadKg)
                .material(material).warrantyMonths(warrantyMonths).usageDuration(usage)
                .obstacles(new HashSet<>(obstacles)).needs(new HashSet<>(needs));
    }

    private static BigDecimal dec(String value) {
        return new BigDecimal(value);
    }
}
