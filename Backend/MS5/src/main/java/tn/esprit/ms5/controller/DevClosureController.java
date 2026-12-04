package tn.esprit.ms5.controller;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import tn.esprit.ms5.service.ActivityClosureJob;

/** PROFIL DEV UNIQUEMENT : lance tout de suite la cloture, pour tester sans attendre 15 minutes. */
@RestController
@RequestMapping("/api/ms5/dev")
@Profile("dev")
@Tag(name = "Dev - Cloture", description = "Profil dev uniquement")
public class DevClosureController {

    private final ActivityClosureJob job;

    public DevClosureController(ActivityClosureJob job) {
        this.job = job;
    }

    @PostMapping("/activity-closure/run")
    @Operation(summary = "Lancer la cloture automatique maintenant (dev)")
    public ActivityClosureJob.Summary run() {
        return job.runOnce();
    }
}