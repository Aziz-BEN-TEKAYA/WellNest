package tn.esprit.ms2.service;

import tn.esprit.ms2.dto.ActivitySessionRequest;
import tn.esprit.ms2.dto.ActivitySessionResponse;
import tn.esprit.ms2.dto.SessionFeedbackRequest;

public interface ActivitySessionCommandService {

    ActivitySessionResponse create(ActivitySessionRequest request);

    ActivitySessionResponse update(Long id, ActivitySessionRequest request);

    void delete(Long id);

    /** Avis du senior sur une seance ; un nouvel avis remplace le precedent. */
    ActivitySessionResponse giveFeedback(Long id, SessionFeedbackRequest request);
}
