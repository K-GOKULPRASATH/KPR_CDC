package com.kpr.pip.aptitude.controller;

import com.kpr.pip.aptitude.dto.response.InternalAttemptSummaryResponse;
import com.kpr.pip.aptitude.dto.response.PagedResponse;
import com.kpr.pip.aptitude.entity.TestAttempt;
import com.kpr.pip.aptitude.repository.TestAttemptRepository;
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
 * Service-to-service aptitude attempt summary endpoint guarded by {@code InternalApiKeyFilter}.
 */
@RestController
@RequestMapping("/api/v1/aptitude/internal/summary")
@PreAuthorize("hasRole('INTERNAL')")
public class InternalSummaryController {

    private final TestAttemptRepository attemptRepository;

    public InternalSummaryController(TestAttemptRepository attemptRepository) {
        this.attemptRepository = attemptRepository;
    }

    @GetMapping("/attempts")
    @Transactional(readOnly = true)
    public ResponseEntity<PagedResponse<InternalAttemptSummaryResponse>> listAttemptSummaries(
        @RequestParam(required = false) Instant updatedSince,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "200") int size
    ) {
        Pageable pageable = PageRequest.of(
            Math.max(0, page),
            Math.min(500, Math.max(1, size)),
            Sort.by(Sort.Direction.ASC, "updatedAt").and(Sort.by(Sort.Direction.ASC, "id"))
        );

        Page<TestAttempt> attempts = updatedSince != null
            ? attemptRepository.findByUpdatedAtGreaterThanEqual(updatedSince, pageable)
            : attemptRepository.findAllWithTest(pageable);

        Page<InternalAttemptSummaryResponse> mapped = attempts.map(a -> new InternalAttemptSummaryResponse(
            a.getId(),
            a.getTest().getId(),
            a.getTest().getTitle(),
            a.getTest().getDepartment(),
            a.getStudentId(),
            a.getStudentEmail(),
            a.getStudentDepartment(),
            a.getStudentPassingYear(),
            a.getStudentDesignation(),
            a.getStatus(),
            a.getRawScore(),
            a.getMaxScore(),
            a.getPercentage(),
            a.isPassed(),
            a.getStrikeCount() != null ? a.getStrikeCount() : 0,
            a.getStartedAt(),
            a.getSubmittedAt(),
            a.getUpdatedAt()
        ));
        return ResponseEntity.ok(PagedResponse.from(mapped));
    }
}
