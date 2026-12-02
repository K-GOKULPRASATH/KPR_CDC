package com.kpr.pip.aptitude.controller;

import com.kpr.pip.aptitude.dto.request.AssignCandidatesRequest;
import com.kpr.pip.aptitude.dto.request.CreateTestRequest;
import com.kpr.pip.aptitude.dto.request.UpdateTestRequest;
import com.kpr.pip.aptitude.dto.response.AdminAttemptSummaryResponse;
import com.kpr.pip.aptitude.dto.response.AdminProctoringReportResponse;
import com.kpr.pip.aptitude.dto.response.AdminTestDetailResponse;
import com.kpr.pip.aptitude.dto.response.AdminTestSummaryResponse;
import com.kpr.pip.aptitude.dto.response.PagedResponse;
import com.kpr.pip.aptitude.dto.response.TestAssignmentResponse;
import com.kpr.pip.aptitude.entity.AttemptStatus;
import com.kpr.pip.aptitude.entity.TestStatus;
import com.kpr.pip.aptitude.security.AptitudeUserPrincipal;
import com.kpr.pip.aptitude.service.TestManagementService;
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
@RequestMapping("/api/v1/aptitude/admin")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class AdminTestController {

    private final TestManagementService testManagementService;

    public AdminTestController(TestManagementService testManagementService) {
        this.testManagementService = testManagementService;
    }

    @PostMapping("/tests")
    public ResponseEntity<AdminTestDetailResponse> createTest(
        @Valid @RequestBody CreateTestRequest request,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(testManagementService.createTest(request, principal));
    }

    @GetMapping("/tests")
    public ResponseEntity<PagedResponse<AdminTestSummaryResponse>> listTests(
        @RequestParam(required = false) TestStatus status,
        @RequestParam(required = false) String department,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(testManagementService.listTests(status, department, page, size, principal));
    }

    @GetMapping("/tests/{testId}")
    public ResponseEntity<AdminTestDetailResponse> getTestDetail(
        @PathVariable UUID testId,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(testManagementService.getTestDetail(testId, principal));
    }

    @PutMapping("/tests/{testId}")
    public ResponseEntity<AdminTestDetailResponse> updateTest(
        @PathVariable UUID testId,
        @Valid @RequestBody UpdateTestRequest request,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(testManagementService.updateTest(testId, request, principal));
    }

    @PostMapping("/tests/{testId}/publish")
    public ResponseEntity<AdminTestDetailResponse> publishTest(
        @PathVariable UUID testId,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(testManagementService.publishTest(testId, principal));
    }

    @PostMapping("/tests/{testId}/archive")
    public ResponseEntity<AdminTestDetailResponse> archiveTest(
        @PathVariable UUID testId,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(testManagementService.archiveTest(testId, principal));
    }

    @PostMapping("/tests/{testId}/assignments")
    public ResponseEntity<TestAssignmentResponse> assignCandidates(
        @PathVariable UUID testId,
        @Valid @RequestBody AssignCandidatesRequest request,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(testManagementService.assignCandidates(testId, request, principal));
    }

    @GetMapping("/tests/{testId}/attempts")
    public ResponseEntity<PagedResponse<AdminAttemptSummaryResponse>> listTestAttempts(
        @PathVariable UUID testId,
        @RequestParam(required = false) AttemptStatus status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(testManagementService.listTestAttempts(testId, status, page, size, principal));
    }

    @GetMapping("/attempts/{attemptId}/report")
    public ResponseEntity<AdminProctoringReportResponse> getAttemptReport(
        @PathVariable UUID attemptId,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(testManagementService.getAttemptReport(attemptId, principal));
    }
}
