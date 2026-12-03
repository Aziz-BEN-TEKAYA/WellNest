package tn.esprit.ms1.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms1.entity.Recommandation;
import tn.esprit.ms1.entity.TypePreference;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static tn.esprit.ms1.service.ServicesTestSupport.*;

@SpringBootTest
@Transactional
class RecommandationServiceTests {

    @Autowired RecommandationService recommandations;
    @Autowired ObjectifService objectifs;
    @Autowired RepasService repas;
    @Autowired HydratationService hydratation;
    @Autowired PreferenceService preferences;

    private long compter(List<Recommandation> liste, String categorie) {
        return liste.stream().filter(r -> categorie.equals(r.getCategorie())).count();
    }

    @Test
    void sansObjectifNiRestrictionAucuneRecommandation() {
        assertTrue(recommandations.lister("t-reco0").isEmpty());
    }

    @Test
    void uneSeuleRecommandationHydratationParJourMemeApresNouvelleSaisie() {
        String user = "t-reco1";
        objectifs.creer(objectif(user, 1800, 1500, LocalDate.now(), null));

        List<Recommandation> avant = recommandations.lister(user);
        assertEquals(1, compter(avant, "HYDRATATION"));
        assertTrue(avant.stream().anyMatch(r -> r.getContenu().contains("1500")));

        hydratation.enregistrerConsommation(eau(user, 200, LocalDate.now()));
        List<Recommandation> apres = recommandations.lister(user);
        assertEquals(1, compter(apres, "HYDRATATION"));
        assertTrue(apres.stream().anyMatch(r -> r.getContenu().contains("1300")));
    }

    @Test
    void recommandationHydratationDisparaitQuandObjectifAtteint() {
        String user = "t-reco2";
        objectifs.creer(objectif(user, 1800, 1000, LocalDate.now(), null));
        recommandations.lister(user);

        hydratation.enregistrerConsommation(eau(user, 1000, LocalDate.now()));
        assertEquals(0, compter(recommandations.lister(user), "HYDRATATION"));
    }

    @Test
    void depassementCaloriqueGenereUnConseil() {
        String user = "t-reco3";
        objectifs.creer(objectif(user, 500, 1500, LocalDate.now(), null));
        repas.ajouter(repas(user, LocalDate.now(), aliment("Grosse assiette", 700)));

        assertTrue(recommandations.lister(user).stream()
                .anyMatch(r -> "NUTRITION".equals(r.getCategorie()) && r.getContenu().contains("depasse")));
    }

    @Test
    void restrictionAvecMotCleDansUnRepasGenereUnRappelPrudent() {
        String user = "t-reco4";
        preferences.ajouter(preference(user, "Sans lactose", TypePreference.RESTRICTION, "lait"));
        repas.ajouter(repas(user, LocalDate.now(), aliment("Lait entier", 90)));

        List<Recommandation> liste = recommandations.lister(user);
        assertEquals(1, compter(liste, "RESTRICTION"));
        assertTrue(liste.stream().anyMatch(r -> r.getContenu().startsWith("Pensez a verifier")));
    }

    @Test
    void restrictionSansMotCleOuSansCorrespondanceNeGenereRien() {
        String user = "t-reco5";
        preferences.ajouter(preference(user, "Sans lactose", TypePreference.RESTRICTION, "lait"));
        repas.ajouter(repas(user, LocalDate.now(), aliment("Riz", 160)));

        assertEquals(0, compter(recommandations.lister(user), "RESTRICTION"));
    }
}
