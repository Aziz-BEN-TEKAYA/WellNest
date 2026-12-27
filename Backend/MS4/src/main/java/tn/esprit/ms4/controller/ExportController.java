package tn.esprit.ms4.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.ms4.dto.ExportRecord;
import tn.esprit.ms4.service.AiExportService;

import java.util.List;

/** Donnees de TOUS les seniors : reserve au compte technique de l'AI Engine et a ADMIN (SecurityConfig). */
@RestController
@RequestMapping(ApiConstants.BASE_PATH + "/export")
@RequiredArgsConstructor
@Tag(name = "Export AI Engine", description = "Donnees au format commun, lues par l'AI Engine")
public class ExportController {

    private final AiExportService exportService;

    @GetMapping("/ai")
    @Operation(summary = "Exporter sommeil, humeur et stress au format commun")
    public List<ExportRecord> exportForAi() {
        return exportService.exportForAi();
    }
}
