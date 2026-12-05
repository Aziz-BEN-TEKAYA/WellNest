package tn.esprit.ms2.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.ms2.entity.ActivitySession;

import java.time.LocalDateTime;
import java.util.List;

public interface ActivitySessionRepository extends JpaRepository<ActivitySession, Long> {

    boolean existsByActivityTypeId(Long activityTypeId);

    List<ActivitySession> findByUserIdOrderByStartTimeDesc(String userId);

    List<ActivitySession> findByUserIdAndStartTimeBetweenOrderByStartTimeAsc(String userId,
                                                                             LocalDateTime from,
                                                                             LocalDateTime to);

    List<ActivitySession> findByActivityTypeCategoryId(Long categoryId);
}
