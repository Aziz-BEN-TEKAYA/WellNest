package tn.esprit.ms5.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import tn.esprit.ms5.dto.export.AiExportRow;
import tn.esprit.ms5.service.AiExportService;

/** Reserve aux roles AI_ENGINE et ADMIN (voir la configuration de securite). */
@RestController
@RequestMapping("/api/ms5/export")
public class AiExportController {

    private final AiExportService exportService;

    public AiExportController(AiExportService exportService) {
        this.exportService = exportService;
    }

    @GetMapping("/ai")
    public List<AiExportRow> export() {
        return exportService.socialInteractions();
    }
}
