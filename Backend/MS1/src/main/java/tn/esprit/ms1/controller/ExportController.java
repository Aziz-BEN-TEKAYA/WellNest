package tn.esprit.ms1.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.ms1.dto.ExportRecord;
import tn.esprit.ms1.service.ExportService;

import java.util.List;

/** Endpoint consomme par MS7 (WellNest AI Engine), format commun defini dans Backend/MS7/README.md. */
@RestController
@RequestMapping("/api/nutrition/export")
public class ExportController {

    private final ExportService service;

    public ExportController(ExportService service) { this.service = service; }

    @GetMapping("/ai")
    public List<ExportRecord> exportForAi() { return service.exportForAi(); }
}
