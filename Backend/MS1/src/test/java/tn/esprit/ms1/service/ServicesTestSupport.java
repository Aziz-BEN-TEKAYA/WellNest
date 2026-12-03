package tn.esprit.ms1.service;

import tn.esprit.ms1.entity.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Fabriques utilisees par les tests de MS1. */
final class ServicesTestSupport {

    private ServicesTestSupport() { }

    static Aliment aliment(String nom, double calories) {
        Aliment a = new Aliment();
        a.setNom(nom);
        a.setQuantite(100.0);
        a.setCalories(calories);
        return a;
    }

    static Repas repas(String user, LocalDate date, Aliment... aliments) {
        Repas r = new Repas();
        r.setUtilisateurId(user);
        r.setNom("Repas test");
        r.setType(TypeRepas.DEJEUNER);
        r.setDate(date);
        r.setAliments(new ArrayList<>(List.of(aliments)));
        return r;
    }

    static SuiviHydratation eau(String user, double ml, LocalDate date) {
        SuiviHydratation s = new SuiviHydratation();
        s.setUtilisateurId(user);
        s.setQuantiteEau(ml);
        s.setDate(date);
        return s;
    }

    static ObjectifNutritionnel objectif(String user, double calories, double eauMl, LocalDate debut, LocalDate fin) {
        ObjectifNutritionnel o = new ObjectifNutritionnel();
        o.setUtilisateurId(user);
        o.setObjectifCalories(calories);
        o.setObjectifEau(eauMl);
        o.setDateDebut(debut);
        o.setDateFin(fin);
        return o;
    }

    static PreferenceAlimentaire preference(String user, String libelle, TypePreference type, String motCle) {
        PreferenceAlimentaire p = new PreferenceAlimentaire();
        p.setUtilisateurId(user);
        p.setLibelle(libelle);
        p.setType(type);
        p.setImportant(type == TypePreference.RESTRICTION);
        p.setMotCle(motCle);
        return p;
    }
}
