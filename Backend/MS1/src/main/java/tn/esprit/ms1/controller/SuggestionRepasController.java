package tn.esprit.ms1.controller;

import tn.esprit.ms1.config.CurrentUser;
import org.springframework.web.bind.annotation.*;
import tn.esprit.ms1.service.SuggestionRepasService;

@RestController
@RequestMapping("/api/nutrition/meal-suggestions")
public class SuggestionRepasController {

    private final SuggestionRepasService service;
    private final CurrentUser currentUser;

    public SuggestionRepasController(SuggestionRepasService service, CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.service = service;
    }

    @GetMapping
    public SuggestionRepasService.Suggestions proposer(@RequestParam String userId) {
        currentUser.requireAccessTo(userId);
        return service.proposer(userId);
    }
}
