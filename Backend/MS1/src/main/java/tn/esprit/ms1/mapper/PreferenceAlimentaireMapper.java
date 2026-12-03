package tn.esprit.ms1.mapper;

import org.springframework.stereotype.Component;
import tn.esprit.ms1.dto.PreferenceAlimentaireRequest;
import tn.esprit.ms1.dto.PreferenceAlimentaireResponse;
import tn.esprit.ms1.entity.PreferenceAlimentaire;

/** Conversions PreferenceAlimentaire <-> DTO. */
@Component
public class PreferenceAlimentaireMapper {

    public PreferenceAlimentaire toEntity(PreferenceAlimentaireRequest request) {
        PreferenceAlimentaire p = new PreferenceAlimentaire();
        p.setUtilisateurId(request.utilisateurId());
        p.setLibelle(request.libelle());
        p.setType(request.type());
        p.setImportant(Boolean.TRUE.equals(request.important()));
        p.setMotCle(request.motCle() == null || request.motCle().isBlank() ? null : request.motCle().trim());
        return p;
    }

    public PreferenceAlimentaireResponse toResponse(PreferenceAlimentaire p) {
        return new PreferenceAlimentaireResponse(p.getId(), p.getUtilisateurId(), p.getLibelle(),
                p.getType(), p.isImportant(), p.getMotCle());
    }
}
