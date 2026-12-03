package com.kpr.pip.compiler.repository;

import com.kpr.pip.compiler.entity.SubmissionCaseResult;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionCaseResultRepository extends JpaRepository<SubmissionCaseResult, UUID> {

    @EntityGraph(attributePaths = "testCase")
    List<SubmissionCaseResult> findBySubmissionIdOrderByCaseOrderAsc(UUID submissionId);
}
