package com.kpr.pip.compiler.controller;

import com.kpr.pip.compiler.dto.response.InternalSubmissionSummaryResponse;
import com.kpr.pip.compiler.dto.response.PagedResponse;
import com.kpr.pip.compiler.entity.CodingSubmission;
import com.kpr.pip.compiler.repository.CodingSubmissionRepository;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Service-to-service coding submission summary endpoint guarded by {@code InternalApiKeyFilter}.
 */
@RestController
@RequestMapping("/api/v1/compiler/internal/summary")
@PreAuthorize("hasRole('INTERNAL')")
public class InternalSummaryController {

    private final CodingSubmissionRepository submissionRepository;

    public InternalSummaryController(CodingSubmissionRepository submissionRepository) {
        this.submissionRepository = submissionRepository;
    }

    @GetMapping("/submissions")
    @Transactional(readOnly = true)
    public ResponseEntity<PagedResponse<InternalSubmissionSummaryResponse>> listSubmissionSummaries(
        @RequestParam(required = false) Instant submittedSince,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "200") int size
    ) {
        Pageable pageable = PageRequest.of(
            Math.max(0, page),
            Math.min(500, Math.max(1, size)),
            Sort.by(Sort.Direction.ASC, "submittedAt").and(Sort.by(Sort.Direction.ASC, "id"))
        );

        Page<CodingSubmission> submissions = submittedSince != null
            ? submissionRepository.findBySubmittedAtGreaterThanEqual(submittedSince, pageable)
            : submissionRepository.findAllWithProblem(pageable);

        Page<InternalSubmissionSummaryResponse> mapped = submissions.map(s -> new InternalSubmissionSummaryResponse(
            s.getId(),
            s.getProblem().getId(),
            s.getProblem().getSlug(),
            s.getProblem().getTitle(),
            s.getProblem().getDifficulty(),
            s.getStudentId(),
            s.getStudentEmail(),
            s.getStudentDepartment(),
            s.getStudentPassingYear(),
            s.getStudentDesignation(),
            s.getLanguage(),
            s.getVerdict(),
            s.getPassedCases() != null ? s.getPassedCases() : 0,
            s.getTotalCases(),
            s.getScorePercentage(),
            s.getExecutionTimeMs() != null ? s.getExecutionTimeMs() : 0L,
            s.getSubmittedAt()
        ));
        return ResponseEntity.ok(PagedResponse.from(mapped));
    }
}
