package tn.esprit.ms1.controller;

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
    private final PreferenceAlimentaireMapper mapper;

    public PreferenceController(PreferenceService service, PreferenceAlimentaireMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PreferenceAlimentaireResponse ajouter(@Valid @RequestBody PreferenceAlimentaireRequest request) {
        return mapper.toResponse(service.ajouter(mapper.toEntity(request)));
    }

    @GetMapping
    public List<PreferenceAlimentaireResponse> lister(@RequestParam(required = false) String userId,
                                                      @RequestParam(required = false) TypePreference type) {
        return service.lister(userId, type).stream().map(mapper::toResponse).toList();
    }

    @GetMapping("/{id}")
    public PreferenceAlimentaireResponse trouver(@PathVariable String id) {
        return mapper.toResponse(service.trouver(id));
    }

    @PutMapping("/{id}")
    public PreferenceAlimentaireResponse modifier(@PathVariable String id,
                                                  @Valid @RequestBody PreferenceAlimentaireRequest request) {
        return mapper.toResponse(service.modifier(id, mapper.toEntity(request)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable String id) { service.supprimer(id); }
}
