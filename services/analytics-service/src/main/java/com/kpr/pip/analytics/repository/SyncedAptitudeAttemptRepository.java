package com.kpr.pip.analytics.repository;

import com.kpr.pip.analytics.entity.SyncedAptitudeAttempt;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyncedAptitudeAttemptRepository extends JpaRepository<SyncedAptitudeAttempt, UUID> {

    List<SyncedAptitudeAttempt> findByStudentIdOrderByStartedAtDesc(UUID studentId, Pageable pageable);
}
