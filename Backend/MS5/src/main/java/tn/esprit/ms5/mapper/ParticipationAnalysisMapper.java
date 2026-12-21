package tn.esprit.ms5.mapper;

import org.springframework.stereotype.Component;

import tn.esprit.ms5.dto.analysis.ParticipationAnalysisResponse;
import tn.esprit.ms5.entity.ParticipationAnalysis;
import tn.esprit.ms5.entity.enums.DataQuality;

/** Conversion manuelle ParticipationAnalysis -> DTO. */
@Component
public class ParticipationAnalysisMapper {

    static final String NOTE_STANDARD = "Analyse fondee uniquement sur les interactions enregistrees : "
            + "l'absence d'enregistrement ne prouve pas une absence d'activite. Ce n'est pas un diagnostic.";
    static final String NOTE_PARTIAL = NOTE_STANDARD
            + " Historique partiel : au moins une des trois periodes de reference ne contient aucun enregistrement.";
    static final String NOTE_INSUFFICIENT = NOTE_STANDARD
            + " Aucune interaction enregistree dans l'historique de reference : comparaison impossible.";

    public ParticipationAnalysisResponse toResponse(ParticipationAnalysis a) {
        String note = a.getQuality() == DataQuality.INSUFFICIENT ? NOTE_INSUFFICIENT
                : a.getQuality() == DataQuality.PARTIAL ? NOTE_PARTIAL : NOTE_STANDARD;
        return new ParticipationAnalysisResponse(a.getId(), a.getPeriodStart(), a.getPeriodEnd(),
                a.getWindowDays(), a.getInteractionCount(), a.getVisitCount(), a.getActivityCount(),
                a.getBaselineAverage(), a.getVariationPercent(), a.getTrend(), a.getQuality(),
                a.getComputedAt(), note);
    }
}