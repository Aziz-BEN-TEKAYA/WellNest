package tn.esprit.ms5.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import tn.esprit.ms5.dto.hub.ActivityHubResponse;
import tn.esprit.ms5.service.ActivityHubService;

@RestController
@RequestMapping("/api/ms5")
public class ActivityHubController {

    private final ActivityHubService hubService;

    public ActivityHubController(ActivityHubService hubService) {
        this.hubService = hubService;
    }

    @GetMapping("/hub")
    public ActivityHubResponse hub() {
        return hubService.hub();
    }
}
