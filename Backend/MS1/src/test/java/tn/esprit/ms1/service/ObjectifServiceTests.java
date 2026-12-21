package tn.esprit.ms1.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms1.entity.ObjectifNutritionnel;
import tn.esprit.ms1.exception.BusinessRuleException;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static tn.esprit.ms1.service.ServicesTestSupport.objectif;

@SpringBootTest
@Transactional
class ObjectifServiceTests {

    @Autowired
    ObjectifService service;

    @Test
    void creerSansStatutDonneActif() {
        ObjectifNutritionnel o = service.creer(objectif("t-obj", 1800, 1500, LocalDate.now(), null));
        assertEquals("ACTIF", o.getStatut());
    }

    @Test
    void dateFinAvantDateDebutEstRefusee() {
        LocalDate today = LocalDate.now();
        assertThrows(BusinessRuleException.class,
                () -> service.creer(objectif("t-obj2", 1800, 1500, today, today.minusDays(1))));
    }

    @Test
    void modifierChangeLesValeurs() {
        ObjectifNutritionnel o = service.creer(objectif("t-obj3", 1800, 1500, LocalDate.now(), null));
        ObjectifNutritionnel m = service.modifier(o.getId(), objectif("t-obj3", 2000, 1800, LocalDate.now(), null));
        assertEquals(2000.0, m.getObjectifCalories());
        assertEquals(1800.0, m.getObjectifEau());
    }
}
