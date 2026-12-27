package tn.esprit.ms6.controller;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import tn.esprit.ms6.dto.KitResponse;
import tn.esprit.ms6.enums.AutonomyNeed;
import tn.esprit.ms6.enums.UsageDuration;
import tn.esprit.ms6.service.KitService;

/** Kit selon le besoin et le budget : GET /api/v1/store/kits?needs=A,B&budget=300 */
@RestController
@RequestMapping("/api/v1/store/kits")
@RequiredArgsConstructor
public class KitController {

    private final KitService kitService;

    @GetMapping
    public KitResponse compose(@RequestParam List<AutonomyNeed> needs,
                               @RequestParam BigDecimal budget,
                               @RequestParam(required = false) UsageDuration usageDuration,
                               @RequestParam(required = false) String userId) {
        return kitService.compose(needs, budget, usageDuration, userId);
    }
}