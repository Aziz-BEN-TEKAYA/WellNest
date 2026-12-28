package tn.esprit.ms2.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms2.entity.ActivityType;
import tn.esprit.ms2.entity.Category;
import tn.esprit.ms2.entity.enums.IntensityLevel;
import tn.esprit.ms2.repository.ActivityTypeRepository;
import tn.esprit.ms2.repository.CategoryRepository;

import java.util.Map;

import static tn.esprit.ms2.entity.enums.IntensityLevel.HIGH;
import static tn.esprit.ms2.entity.enums.IntensityLevel.LOW;
import static tn.esprit.ms2.entity.enums.IntensityLevel.MODERATE;

/**
 * Insere les categories et types d'activite de depart si la base est vide.
 * Valeurs MET indicatives (Compendium of Physical Activities).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final CategoryRepository categoryRepository;
    private final ActivityTypeRepository activityTypeRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (categoryRepository.count() > 0) {
            addAccents();
            return;
        }

        Category marche = category("Marche", "Marches à l'extérieur ou en intérieur", "walk", LOW);
        Category equilibre = category("Équilibre", "Exercices pour prévenir les chutes", "balance", LOW);
        Category renforcement = category("Renforcement musculaire", "Exercices avec poids léger ou élastique",
                "dumbbell", MODERATE);
        Category souplesse = category("Souplesse et étirements", "Mobilité articulaire et étirements doux",
                "stretch", LOW);
        Category aquatique = category("Activités aquatiques", "Activités en piscine, sans impact", "swim", MODERATE);
        Category quotidien = category("Activités du quotidien", "Jardinage, ménage et autres tâches actives",
                "home", LOW);

        type("Marche lente", LOW, 2.8, true, marche);
        type("Marche active", MODERATE, 3.5, true, marche);
        type("Marche nordique", MODERATE, 4.8, true, marche);
        type("Course à pied", HIGH, 8.0, false, marche);
        type("Tai-chi", LOW, 3.0, true, equilibre);
        type("Exercices d'équilibre", LOW, 2.3, true, equilibre);
        type("Gym douce sur chaise", LOW, 2.8, true, renforcement);
        type("Renforcement avec élastique", MODERATE, 3.5, true, renforcement);
        type("Yoga doux", LOW, 2.5, true, souplesse);
        type("Étirements", LOW, 2.3, true, souplesse);
        type("Aquagym", MODERATE, 5.3, true, aquatique);
        type("Natation lente", MODERATE, 5.8, true, aquatique);
        type("Jardinage", MODERATE, 3.8, true, quotidien);
        type("Tâches ménagères", LOW, 3.3, true, quotidien);

        log.info("Donnees initiales inserees : {} categories, {} types d'activite",
                categoryRepository.count(), activityTypeRepository.count());
    }

    /** Noms d'abord enregistres sans accents (« Equilibre ») -> corriges une fois dans une base deja remplie. */
    private static final Map<String, String> ACCENTS = Map.ofEntries(
            Map.entry("Equilibre", "Équilibre"),
            Map.entry("Souplesse et etirements", "Souplesse et étirements"),
            Map.entry("Activites aquatiques", "Activités aquatiques"),
            Map.entry("Activites du quotidien", "Activités du quotidien"),
            Map.entry("Course a pied", "Course à pied"),
            Map.entry("Exercices d'equilibre", "Exercices d'équilibre"),
            Map.entry("Renforcement avec elastique", "Renforcement avec élastique"),
            Map.entry("Etirements", "Étirements"),
            Map.entry("Taches menageres", "Tâches ménagères"),
            Map.entry("Marches a l'exterieur ou en interieur", "Marches à l'extérieur ou en intérieur"),
            Map.entry("Exercices pour prevenir les chutes", "Exercices pour prévenir les chutes"),
            Map.entry("Exercices avec poids leger ou elastique", "Exercices avec poids léger ou élastique"),
            Map.entry("Mobilite articulaire et etirements doux", "Mobilité articulaire et étirements doux"),
            Map.entry("Activites en piscine, sans impact", "Activités en piscine, sans impact"),
            Map.entry("Jardinage, menage et autres taches actives", "Jardinage, ménage et autres tâches actives"));

    private void addAccents() {
        int fixed = 0;
        for (Category c : categoryRepository.findAll()) {
            String name = ACCENTS.get(c.getName());
            String description = ACCENTS.get(c.getDescription());
            if (name != null) c.setName(name);
            if (description != null) c.setDescription(description);
            if (name != null || description != null) fixed++;
        }
        for (ActivityType t : activityTypeRepository.findAll()) {
            String name = ACCENTS.get(t.getName());
            if (name != null) {
                t.setName(name);
                fixed++;
            }
        }
        if (fixed > 0) log.info("Referentiel des activites : {} nom(s) corrige(s) avec leurs accents", fixed);
    }

    private Category category(String name, String description, String icon, IntensityLevel defaultIntensity) {
        return categoryRepository.save(Category.builder()
                .name(name)
                .description(description)
                .icon(icon)
                .defaultIntensity(defaultIntensity)
                .build());
    }

    private void type(String name, IntensityLevel intensity, double met, boolean suitableForSeniors,
                      Category category) {
        ActivityType type = ActivityType.builder()
                .name(name)
                .intensity(intensity)
                .metValue(met)
                .suitableForSeniors(suitableForSeniors)
                .category(category)
                .build();
        category.getActivityTypes().add(type);
        activityTypeRepository.save(type);
    }
}
