package tn.esprit.ms1.service;

import org.springframework.stereotype.Service;
import tn.esprit.ms1.dto.ExportRecord;
import tn.esprit.ms1.entity.Repas;
import tn.esprit.ms1.entity.SuiviHydratation;
import tn.esprit.ms1.repository.RepasRepository;
import tn.esprit.ms1.repository.SuiviHydratationRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Donnees lues par MS7 : un total par utilisateur et par jour (calories, eau). */
@Service
public class ExportService {

    private final RepasRepository repas;
    private final SuiviHydratationRepository eau;

    public ExportService(RepasRepository repas, SuiviHydratationRepository eau) {
        this.repas = repas;
        this.eau = eau;
    }

    public List<ExportRecord> exportForAi() {
        List<ExportRecord> out = new ArrayList<>();

        // Calories : somme par (utilisateur, jour).
        Map<String, Double> calories = new TreeMap<>();
        for (Repas r : repas.findAll()) {
            calories.merge(cle(r.getUtilisateurId(), r.getDate()), r.getCaloriesTotales(), Double::sum);
        }
        calories.forEach((cle, total) -> out.add(enregistrement(cle, "daily_calories", total, "kcal", "MANUAL")));

        // Eau : somme par (utilisateur, jour) ; SYNTHETIC si une saisie du jour est simulee.
        Map<String, Double> eauMl = new TreeMap<>();
        Map<String, Boolean> simule = new TreeMap<>();
        for (SuiviHydratation s : eau.findAll()) {
            String cle = cle(s.getUtilisateurId(), s.getDate());
            eauMl.merge(cle, s.getQuantiteEau(), Double::sum);
            if ("SIMULATION".equalsIgnoreCase(s.getSource())) simule.put(cle, true);
        }
        eauMl.forEach((cle, total) -> out.add(enregistrement(cle, "daily_water_ml", total, "ml",
                simule.containsKey(cle) ? "SYNTHETIC" : "MANUAL")));
        return out;
    }

    /** Cle « utilisateur|AAAA-MM-JJ » ; le separateur « | » n'apparait pas dans un identifiant. */
    private String cle(String utilisateurId, LocalDate date) {
        return utilisateurId + "|" + date;
    }

    private ExportRecord enregistrement(String cle, String metric, double valeur, String unite, String source) {
        int i = cle.lastIndexOf('|');
        String utilisateurId = cle.substring(0, i);
        LocalDate jour = LocalDate.parse(cle.substring(i + 1));
        return new ExportRecord(utilisateurId, jour.atStartOfDay(), metric, valeur, unite, source, "COMPLETE");
    }
}
