package tn.esprit.ms1.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.ms1.client.HealthProfileClient;
import tn.esprit.ms1.client.UserAllergies;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@SpringBootTest
class SuggestionRepasTests {

    @Autowired SuggestionRepasService service;
    @MockitoBean HealthProfileClient sante;

    @Test
    void lesAllergenesSontEcartes() {
        when(sante.allergies("s1")).thenReturn(new UserAllergies("s1", List.of("Lactose"), null));

        var resultat = service.proposer("s1");
        assertFalse(resultat.repas().isEmpty());
        assertTrue(resultat.repas().stream().noneMatch(i -> i.contient().contains("lactose")));
    }

    @Test
    void sansVerificationAucuneIdee() {
        when(sante.allergies("s2")).thenReturn(new UserAllergies("s2", List.of(), false));

        assertTrue(service.proposer("s2").repas().isEmpty());
    }
}
