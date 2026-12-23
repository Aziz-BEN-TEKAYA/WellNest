package tn.esprit.ms1.controller;

import tn.esprit.ms1.config.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.ms1.dto.PreferenceAlimentaireRequest;
import tn.esprit.ms1.dto.PreferenceAlimentaireResponse;
import tn.esprit.ms1.entity.TypePreference;
import tn.esprit.ms1.mapper.PreferenceAlimentaireMapper;
import tn.esprit.ms1.service.PreferenceService;

import java.util.List;

/** F3.2 : preferences et restrictions alimentaires. */
@RestController
@RequestMapping("/api/nutrition/preferences")
public class PreferenceController {

    private final PreferenceService service;
    private final CurrentUser currentUser;
    private final PreferenceAlimentaireMapper mapper;

    public PreferenceController(PreferenceService service, PreferenceAlimentaireMapper mapper, CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PreferenceAlimentaireResponse ajouter(@Valid @RequestBody PreferenceAlimentaireRequest request) {
        currentUser.requireAccessTo(request.utilisateurId());
        return mapper.toResponse(service.ajouter(mapper.toEntity(request)));
    }

    @GetMapping
    public List<PreferenceAlimentaireResponse> lister(@RequestParam(required = false) String userId,
                                                      @RequestParam(required = false) TypePreference type) {
        currentUser.requireAccessTo(userId);
        return service.lister(userId, type).stream().map(mapper::toResponse).toList();
    }

    @GetMapping("/{id}")
    public PreferenceAlimentaireResponse trouver(@PathVariable String id) {
        currentUser.requireAccessTo(service.trouver(id).getUtilisateurId());
        return mapper.toResponse(service.trouver(id));
    }

    @PutMapping("/{id}")
    public PreferenceAlimentaireResponse modifier(@PathVariable String id,
                                                  @Valid @RequestBody PreferenceAlimentaireRequest request) {
        currentUser.requireAccessTo(service.trouver(id).getUtilisateurId());
        currentUser.requireAccessTo(request.utilisateurId());
        return mapper.toResponse(service.modifier(id, mapper.toEntity(request)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable String id) {
        currentUser.requireAccessTo(service.trouver(id).getUtilisateurId());
        service.supprimer(id);
    }
}
