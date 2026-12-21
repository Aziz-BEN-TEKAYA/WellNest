package tn.esprit.ms1.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms1.entity.PreferenceAlimentaire;
import tn.esprit.ms1.entity.TypePreference;
import tn.esprit.ms1.exception.NotFoundException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static tn.esprit.ms1.service.ServicesTestSupport.preference;

@SpringBootTest
@Transactional
class PreferenceServiceTests {

    @Autowired
    PreferenceService service;

    @Test
    void ajouterEtListerParType() {
        service.ajouter(preference("t-pref", "Sans lactose", TypePreference.RESTRICTION, "lait"));
        service.ajouter(preference("t-pref", "J'aime : poisson", TypePreference.AIME, null));

        assertEquals(2, service.lister("t-pref", null).size());
        assertEquals(1, service.lister("t-pref", TypePreference.RESTRICTION).size());
    }

    @Test
    void modifierMetAJourLesChamps() {
        PreferenceAlimentaire p = service.ajouter(preference("t-pref2", "Peu sale", TypePreference.EVITE, null));
        PreferenceAlimentaire m = service.modifier(p.getId(),
                preference("t-pref2", "Peu sale, conseil medical", TypePreference.RESTRICTION, "sel"));
        assertEquals("Peu sale, conseil medical", m.getLibelle());
        assertEquals(TypePreference.RESTRICTION, m.getType());
        assertEquals("sel", m.getMotCle());
    }

    @Test
    void supprimerPuisTrouverLeveNotFound() {
        PreferenceAlimentaire p = service.ajouter(preference("t-pref3", "Sans gluten", TypePreference.RESTRICTION, "ble"));
        service.supprimer(p.getId());
        assertThrows(NotFoundException.class, () -> service.trouver(p.getId()));
    }
}
