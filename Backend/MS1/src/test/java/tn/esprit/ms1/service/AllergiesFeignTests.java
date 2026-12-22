package tn.esprit.ms1.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms1.client.HealthProfileClient;
import tn.esprit.ms1.client.UserAllergies;
import tn.esprit.ms1.entity.Repas;
import tn.esprit.ms1.exception.AllergeneDetecteException;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static tn.esprit.ms1.service.ServicesTestSupport.aliment;
import static tn.esprit.ms1.service.ServicesTestSupport.repas;

/** S1 : MS1 appelle MS3 (Feign) et refuse un repas qui contient une allergie. MS3 est simule. */
@SpringBootTest
@Transactional
class AllergiesFeignTests {

    @Autowired RepasService service;
    @Autowired RecommandationService recommandations;

    @MockitoBean HealthProfileClient sante;

    @Test
    void repasAvecAllergeneEstRefuse() {
        when(sante.allergies("t-allergie")).thenReturn(new UserAllergies("t-allergie", List.of("Arachide"), null));

        AllergeneDetecteException e = assertThrows(AllergeneDetecteException.class, () ->
                service.ajouter(repas("t-allergie", LocalDate.now(), aliment("Beurre d'ARACHIDE", 200))));
        assertEquals("Ce repas contient Arachide : allergie declaree dans le profil sante", e.getMessage());
    }

    @Test
    void repasSansAllergeneEstAccepteEtVerifie() {
        when(sante.allergies("t-ok")).thenReturn(new UserAllergies("t-ok", List.of("Arachide"), null));

        Repas r = service.ajouter(repas("t-ok", LocalDate.now(), aliment("Riz", 160)));
        assertEquals(160.0, r.getCaloriesTotales());
        assertEquals(Boolean.TRUE, r.getAllergiesVerifiees());
    }

    @Test
    void pasDeProfilLeRepasEstAccepte() {
        when(sante.allergies("t-noprofil")).thenReturn(new UserAllergies("t-noprofil", List.of(), true));

        Repas r = service.ajouter(repas("t-noprofil", LocalDate.now(), aliment("Arachides grillees", 300)));
        assertEquals(Boolean.TRUE, r.getAllergiesVerifiees());
    }

    @Test
    void ms3IndisponibleLeRepasEstAccepteAvecAvertissement() {
        // reponse du fallback : verified = false
        when(sante.allergies("t-panne")).thenReturn(new UserAllergies("t-panne", List.of(), false));

        Repas r = service.ajouter(repas("t-panne", LocalDate.now(), aliment("Riz", 160)));
        assertEquals(Boolean.FALSE, r.getAllergiesVerifiees());
        assertTrue(recommandations.lister("t-panne").stream()
                .anyMatch(x -> "ALLERGENES".equals(x.getCategorie())
                        && x.getContenu().contains("Verifiez les allergenes")));
    }

    @Test
    void erreurInattendueDuClientEstTraiteeCommeUnePanne() {
        when(sante.allergies("t-erreur")).thenThrow(new IllegalStateException("boom"));

        Repas r = service.ajouter(repas("t-erreur", LocalDate.now(), aliment("Riz", 160)));
        assertEquals(Boolean.FALSE, r.getAllergiesVerifiees());
    }
}
