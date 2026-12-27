package tn.esprit.ms6.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import tn.esprit.ms6.dto.AdminStatsResponse;
import tn.esprit.ms6.service.AdminStatsService;

/** Espace administrateur : réservé au rôle ADMIN (voir SecurityConfig). */
@RestController
@RequestMapping("/api/v1/store/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminStatsService adminStatsService;

    /** GET /api/v1/store/admin/stats?lowStockThreshold=5 (le seuil est facultatif, 3 par défaut). */
    @GetMapping("/stats")
    public AdminStatsResponse stats(@RequestParam(required = false) Integer lowStockThreshold) {
        return adminStatsService.compute(lowStockThreshold);
    }
}