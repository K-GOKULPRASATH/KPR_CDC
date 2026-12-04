package com.kpr.pip.analytics.repository;

import com.kpr.pip.analytics.entity.SyncedCodingSubmission;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyncedCodingSubmissionRepository extends JpaRepository<SyncedCodingSubmission, UUID> {

    List<SyncedCodingSubmission> findByStudentIdOrderBySubmittedAtDesc(UUID studentId, Pageable pageable);
}
