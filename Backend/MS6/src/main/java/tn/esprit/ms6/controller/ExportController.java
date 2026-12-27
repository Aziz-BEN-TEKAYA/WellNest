package tn.esprit.ms6.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.ms6.dto.ExportRecord;
import tn.esprit.ms6.service.AiExportService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/store/export")
@RequiredArgsConstructor
@Tag(name = "Export AI Engine", description = "Données au format commun, lues par l'AI Engine")
public class ExportController {

    private final AiExportService exportService;

    @GetMapping("/ai")
    @Operation(summary = "Exporter les commandes au format commun")
    public List<ExportRecord> exportForAi() {
        return exportService.exportForAi();
    }
}