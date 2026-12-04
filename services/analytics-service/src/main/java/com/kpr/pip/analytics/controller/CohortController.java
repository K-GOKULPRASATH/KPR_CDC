package com.kpr.pip.analytics.controller;

import com.kpr.pip.analytics.dto.request.CreateCohortRequest;
import com.kpr.pip.analytics.dto.request.UpdateCohortMembersRequest;
import com.kpr.pip.analytics.dto.request.UpdateCohortRequest;
import com.kpr.pip.analytics.dto.response.CohortDetailResponse;
import com.kpr.pip.analytics.dto.response.CohortSummaryResponse;
import com.kpr.pip.analytics.dto.response.PagedResponse;
import com.kpr.pip.analytics.dto.response.StudentReadinessSummaryResponse;
import com.kpr.pip.analytics.entity.CohortType;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import com.kpr.pip.analytics.service.CohortService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics/cohorts")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class CohortController {

    private final CohortService cohortService;

    public CohortController(CohortService cohortService) {
        this.cohortService = cohortService;
    }

    @PostMapping
    public ResponseEntity<CohortDetailResponse> createCohort(
        @Valid @RequestBody CreateCohortRequest request,
        @AuthenticationPrincipal AnalyticsUserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cohortService.createCohort(request, principal));
    }

    @GetMapping
    public ResponseEntity<PagedResponse<CohortSummaryResponse>> listCohorts(
        @AuthenticationPrincipal AnalyticsUserPrincipal principal,
        @RequestParam(required = false) String department,
        @RequestParam(required = false) Integer passingYear,
        @RequestParam(required = false) CohortType cohortType,
        @RequestParam(required = false) Boolean archived,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(cohortService.listCohorts(
            principal,
            department,
            passingYear,
            cohortType,
            archived,
            page,
            size
        ));
    }

    @GetMapping("/{cohortId}")
    public ResponseEntity<CohortDetailResponse> getCohort(
        @PathVariable UUID cohortId,
        @AuthenticationPrincipal AnalyticsUserPrincipal principal
    ) {
        return ResponseEntity.ok(cohortService.getCohort(cohortId, principal));
    }

    @PutMapping("/{cohortId}")
    public ResponseEntity<CohortDetailResponse> updateCohort(
        @PathVariable UUID cohortId,
        @Valid @RequestBody UpdateCohortRequest request,
        @AuthenticationPrincipal AnalyticsUserPrincipal principal
    ) {
        return ResponseEntity.ok(cohortService.updateCohort(cohortId, request, principal));
    }

    @PostMapping("/{cohortId}/members")
    public ResponseEntity<CohortDetailResponse> updateMembers(
        @PathVariable UUID cohortId,
        @Valid @RequestBody UpdateCohortMembersRequest request,
        @AuthenticationPrincipal AnalyticsUserPrincipal principal
    ) {
        return ResponseEntity.ok(cohortService.updateMembers(cohortId, request, principal));
    }

    @GetMapping("/{cohortId}/members")
    public ResponseEntity<PagedResponse<StudentReadinessSummaryResponse>> listMembers(
        @PathVariable UUID cohortId,
        @AuthenticationPrincipal AnalyticsUserPrincipal principal,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(cohortService.listMembers(cohortId, principal, page, size));
    }
}
