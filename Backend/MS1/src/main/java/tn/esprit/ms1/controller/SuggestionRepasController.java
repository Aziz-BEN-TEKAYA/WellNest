package tn.esprit.ms1.controller;

import org.springframework.web.bind.annotation.*;
import tn.esprit.ms1.service.SuggestionRepasService;

@RestController
@RequestMapping("/api/nutrition/meal-suggestions")
public class SuggestionRepasController {

    private final SuggestionRepasService service;

    public SuggestionRepasController(SuggestionRepasService service) {
        this.service = service;
    }

    @GetMapping
    public SuggestionRepasService.Suggestions proposer(@RequestParam String userId) {
        return service.proposer(userId);
    }
}
