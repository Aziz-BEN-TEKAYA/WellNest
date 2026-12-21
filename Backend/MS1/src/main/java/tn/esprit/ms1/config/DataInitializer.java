package tn.esprit.ms1.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.esprit.ms1.entity.*;
import tn.esprit.ms1.repository.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Donnees de DEMONSTRATION simulees (source « SIMULATION ») inserees si la base est vide.
 * Desactivable avec wellnest.seed.enabled=false.
 */
@Component
@ConditionalOnProperty(name = "wellnest.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataInitializer implements CommandLineRunner {

    static final String USER = "U-0042";

    private final RepasRepository repas;
    private final SuiviHydratationRepository eau;
    private final ObjectifNutritionnelRepository objectifs;
    private final PreferenceAlimentaireRepository preferences;

    public DataInitializer(RepasRepository repas, SuiviHydratationRepository eau,
                           ObjectifNutritionnelRepository objectifs, PreferenceAlimentaireRepository preferences) {
        this.repas = repas;
        this.eau = eau;
        this.objectifs = objectifs;
        this.preferences = preferences;
    }

    @Override
    public void run(String... args) {
        if (repas.count() > 0 || eau.count() > 0 || objectifs.count() > 0 || preferences.count() > 0) return;

        LocalDate today = LocalDate.now();

        ObjectifNutritionnel objectif = new ObjectifNutritionnel();
        objectif.setUtilisateurId(USER);
        objectif.setObjectifCalories(1800.0);
        objectif.setObjectifEau(1500.0);
        objectif.setDateDebut(today.minusDays(7));
        objectifs.save(objectif);

        preference("Peu sale, conseil medical", TypePreference.RESTRICTION, true, "sel");
        preference("Sans lactose", TypePreference.RESTRICTION, true, "lait");
        preference("J'aime : poisson, legumes", TypePreference.AIME, false, null);
        preference("J'evite : epices fortes", TypePreference.EVITE, false, null);

        for (int i = 2; i >= 0; i--) {
            LocalDate jour = today.minusDays(i);
            repas("Petit-dejeuner", TypeRepas.PETIT_DEJEUNER, jour,
                    aliment("Pain complet", 60, 150), aliment("Fromage frais", 40, 80), aliment("The", 200, 0));
            repas("Dejeuner", TypeRepas.DEJEUNER, jour,
                    aliment("Poisson grille", 150, 250), aliment("Riz", 120, 160), aliment("Salade de carottes", 100, 45));
            if (i > 0) {
                repas("Diner", TypeRepas.DINER, jour,
                        aliment("Soupe de legumes", 300, 120), aliment("Yaourt sans lactose", 125, 70));
            }
            int verres = i == 0 ? 4 : 6 + (i % 2);
            for (int v = 0; v < verres; v++) {
                SuiviHydratation s = new SuiviHydratation();
                s.setUtilisateurId(USER);
                s.setQuantiteEau(200.0);
                s.setDate(jour);
                s.setSource("SIMULATION");
                eau.save(s);
            }
        }
    }

    private void preference(String libelle, TypePreference type, boolean important, String motCle) {
        PreferenceAlimentaire p = new PreferenceAlimentaire();
        p.setUtilisateurId(USER);
        p.setLibelle(libelle);
        p.setType(type);
        p.setImportant(important);
        p.setMotCle(motCle);
        preferences.save(p);
    }

    private Aliment aliment(String nom, double quantite, double calories) {
        Aliment a = new Aliment();
        a.setNom(nom);
        a.setQuantite(quantite);
        a.setCalories(calories);
        return a;
    }

    private void repas(String nom, TypeRepas type, LocalDate jour, Aliment... aliments) {
        Repas r = new Repas();
        r.setUtilisateurId(USER);
        r.setNom(nom);
        r.setType(type);
        r.setDate(jour);
        r.setAliments(new ArrayList<>(List.of(aliments)));
        repas.save(r);
    }
}
