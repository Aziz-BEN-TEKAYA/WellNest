package tn.esprit.ms1.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms1.dto.ExportRecord;
import tn.esprit.ms1.entity.SuiviHydratation;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static tn.esprit.ms1.service.ServicesTestSupport.*;

@SpringBootTest
@Transactional
class ExportServiceTests {

    @Autowired ExportService export;
    @Autowired RepasService repas;
    @Autowired HydratationService hydratation;

    @Test
    void exportAgregueCaloriesEtEauParJourEtParUtilisateur() {
        String user = "t-export";
        LocalDate today = LocalDate.now();
        repas.ajouter(repas(user, today, aliment("Riz", 160)));
        repas.ajouter(repas(user, today, aliment("Poisson", 250)));
        hydratation.enregistrerConsommation(eau(user, 200, today));
        hydratation.enregistrerConsommation(eau(user, 300, today));

        List<ExportRecord> mine = export.exportForAi().stream().filter(r -> user.equals(r.userId())).toList();
        assertEquals(2, mine.size());

        ExportRecord cal = mine.stream().filter(r -> "daily_calories".equals(r.metric())).findFirst().orElseThrow();
        assertEquals(410.0, cal.value());
        assertEquals("kcal", cal.unit());

        ExportRecord water = mine.stream().filter(r -> "daily_water_ml".equals(r.metric())).findFirst().orElseThrow();
        assertEquals(500.0, water.value());
        assertEquals("MANUAL", water.source());
    }

    @Test
    void saisieSimuleeEstMarqueeSynthetic() {
        String user = "t-export2";
        SuiviHydratation s = eau(user, 200, LocalDate.now());
        s.setSource("SIMULATION");
        hydratation.enregistrerConsommation(s);

        assertTrue(export.exportForAi().stream()
                .anyMatch(r -> user.equals(r.userId()) && "SYNTHETIC".equals(r.source())));
    }
}
