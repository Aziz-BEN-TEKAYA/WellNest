package tn.esprit.ms1.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.esprit.ms1.entity.TypeRepas;

import java.time.LocalDate;
import java.util.List;

/** allergiesVerifiees n'apparait qu'a la creation / modification d'un repas (false = MS3 indisponible). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RepasResponse(
        String id,
        String utilisateurId,
        String nom,
        TypeRepas type,
        LocalDate date,
        List<AlimentDto> aliments,
        Double caloriesTotales,
        Boolean allergiesVerifiees
) {
}
