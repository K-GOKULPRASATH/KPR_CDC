package com.kpr.pip.aptitude.repository;

import com.kpr.pip.aptitude.entity.ProctoringEvent;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProctoringEventRepository extends JpaRepository<ProctoringEvent, UUID> {

    Optional<ProctoringEvent> findByAttemptIdAndClientEventId(UUID attemptId, UUID clientEventId);

    List<ProctoringEvent> findByAttemptIdOrderByOccurredAtAsc(UUID attemptId);
}
