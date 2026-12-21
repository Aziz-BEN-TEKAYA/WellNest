package tn.esprit.ms2.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms2.dto.ActivitySessionRequest;
import tn.esprit.ms2.dto.ActivitySessionResponse;
import tn.esprit.ms2.dto.CategoryActivityStats;
import tn.esprit.ms2.dto.SessionFeedbackRequest;
import tn.esprit.ms2.entity.ActivitySession;
import tn.esprit.ms2.entity.ActivityType;
import tn.esprit.ms2.event.ActivitySessionCompletedEvent;
import tn.esprit.ms2.event.SessionReviewedEvent;
import tn.esprit.ms2.exception.ResourceNotFoundException;
import tn.esprit.ms2.mapper.ActivitySessionMapper;
import tn.esprit.ms2.repository.ActivitySessionRepository;
import tn.esprit.ms2.repository.ActivityTypeRepository;
import tn.esprit.ms2.service.ActivitySessionAssignmentService;
import tn.esprit.ms2.service.ActivitySessionCommandService;
import tn.esprit.ms2.service.ActivitySessionQueryService;
import tn.esprit.ms2.service.support.Periods;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ActivitySessionServiceImpl
        implements ActivitySessionQueryService, ActivitySessionCommandService, ActivitySessionAssignmentService {

    private final ActivitySessionRepository sessionRepository;
    private final ActivityTypeRepository activityTypeRepository;
    private final ActivitySessionMapper sessionMapper;
    private final ApplicationEventPublisher events;

    @Override
    public List<ActivitySessionResponse> findByUser(String userId, Long categoryId, LocalDate from, LocalDate to) {
        Periods.requireOrderedFilter(from, to);
        LocalDateTime start = Periods.startOfDay(from);
        LocalDateTime end = Periods.endOfDay(to);
        List<ActivitySession> sessions = categoryId == null
                ? sessionRepository.findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(userId, start, end)
                : sessionRepository.findByUserIdAndActivityTypeCategoryIdAndStartTimeBetweenOrderByStartTimeAsc(
                        userId, categoryId, start, end);
        return sessions.stream().map(sessionMapper::toResponse).toList();
    }

    @Override
    public List<CategoryActivityStats> statsByCategory(String userId, LocalDate from, LocalDate to) {
        Periods.requireOrderedFilter(from, to);
        return sessionRepository.statsByCategory(userId, Periods.startOfDay(from), Periods.endOfDay(to));
    }

    @Override
    public ActivitySessionResponse findById(Long id) {
        return sessionMapper.toResponse(getOrThrow(id));
    }

    @Override
    @Transactional
    public ActivitySessionResponse create(ActivitySessionRequest request) {
        ActivityType type = getTypeOrThrow(request.activityTypeId());
        int duration = Periods.durationMinutes(request.startTime(), request.endTime(), request.durationMinutes());
        ActivitySession saved = sessionRepository.save(sessionMapper.toEntity(request, type, duration));
        // Envoye dans Kafka apres le commit (voir ActivityEventKafkaPublisher)
        events.publishEvent(ActivitySessionCompletedEvent.from(saved));
        return sessionMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public ActivitySessionResponse update(Long id, ActivitySessionRequest request) {
        ActivitySession session = getOrThrow(id);
        ActivityType type = getTypeOrThrow(request.activityTypeId());
        int duration = Periods.durationMinutes(request.startTime(), request.endTime(), request.durationMinutes());
        sessionMapper.updateEntity(session, request, type, duration);
        return sessionMapper.toResponse(session);
    }

    @Override
    @Transactional
    public ActivitySessionResponse giveFeedback(Long id, SessionFeedbackRequest request) {
        ActivitySession session = getOrThrow(id);
        session.setFeedbackRating(request.rating());
        session.setFeedbackComment(request.comment() == null || request.comment().isBlank() ? null : request.comment().strip());
        session.setFeedbackRecommended(request.recommended());
        session.setFeedbackAt(Instant.now());
        // Envoye dans Kafka apres le commit : alimente le hub d'activites d'Accompagnement familial (MS5)
        events.publishEvent(SessionReviewedEvent.from(session));
        return sessionMapper.toResponse(session);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        ActivitySession session = getOrThrow(id);
        session.detachFromActivityType();
        sessionRepository.delete(session);
    }

    @Override
    @Transactional
    public ActivitySessionResponse assignToActivityType(Long sessionId, Long activityTypeId) {
        ActivitySession session = getOrThrow(sessionId);
        session.assignToActivityType(getTypeOrThrow(activityTypeId));
        return sessionMapper.toResponse(session);
    }

    private ActivitySession getOrThrow(Long id) {
        return sessionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Seance", id));
    }

    private ActivityType getTypeOrThrow(Long id) {
        return activityTypeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Type d'activite", id));
    }
}
