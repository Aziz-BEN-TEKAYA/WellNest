package tn.esprit.ms2.service;

import tn.esprit.ms2.dto.ActivitySessionResponse;
import tn.esprit.ms2.dto.CategoryActivityStats;

import java.time.LocalDate;
import java.util.List;

public interface ActivitySessionQueryService {

    /** Seances d'un utilisateur, filtrees par categorie et par periode (filtres facultatifs). */
    List<ActivitySessionResponse> findByUser(String userId, Long categoryId, LocalDate from, LocalDate to);

    /** Nombre de seances, minutes, distance et effort moyen par categorie (la plus pratiquee en premier). */
    List<CategoryActivityStats> statsByCategory(String userId, LocalDate from, LocalDate to);

    ActivitySessionResponse findById(Long id);
}
