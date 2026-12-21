package tn.esprit.ms1.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms1.entity.Repas;
import tn.esprit.ms1.exception.NotFoundException;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static tn.esprit.ms1.service.ServicesTestSupport.aliment;
import static tn.esprit.ms1.service.ServicesTestSupport.repas;

@SpringBootTest
@Transactional
class RepasServiceTests {

    @Autowired
    RepasService service;

    @Test
    void ajouterCalculeLesCaloriesTotales() {
        Repas r = service.ajouter(repas("t-repas", LocalDate.now(), aliment("Riz", 160), aliment("Poisson", 250)));
        assertEquals(410.0, r.getCaloriesTotales());
    }

    @Test
    void listerFiltreParUtilisateurEtDate() {
        LocalDate today = LocalDate.now();
        service.ajouter(repas("t-liste", today, aliment("Pain", 150)));
        service.ajouter(repas("t-liste", today.minusDays(1), aliment("Pain", 150)));
        assertEquals(2, service.lister("t-liste", null).size());
        assertEquals(1, service.lister("t-liste", today).size());
    }

    @Test
    void modifierRecalculeLesCalories() {
        Repas r = service.ajouter(repas("t-modif", LocalDate.now(), aliment("Pain", 150)));
        Repas modifie = service.modifier(r.getId(), repas("t-modif", LocalDate.now(), aliment("Soupe", 100)));
        assertEquals(100.0, modifie.getCaloriesTotales());
    }

    @Test
    void trouverInexistantLeveNotFound() {
        assertThrows(NotFoundException.class, () -> service.trouver("inexistant"));
    }
}
