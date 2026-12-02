package com.kpr.pip.aptitude.controller;

import com.kpr.pip.aptitude.dto.request.StartAttemptRequest;
import com.kpr.pip.aptitude.dto.response.AttemptSessionResponse;
import com.kpr.pip.aptitude.dto.response.StudentTestDetailResponse;
import com.kpr.pip.aptitude.dto.response.StudentTestListItemResponse;
import com.kpr.pip.aptitude.security.AptitudeUserPrincipal;
import com.kpr.pip.aptitude.service.AttemptLifecycleService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/aptitude/tests")
@PreAuthorize("hasRole('STUDENT')")
public class StudentTestController {

    private final AttemptLifecycleService attemptLifecycleService;

    public StudentTestController(AttemptLifecycleService attemptLifecycleService) {
        this.attemptLifecycleService = attemptLifecycleService;
    }

    @GetMapping
    public ResponseEntity<List<StudentTestListItemResponse>> listEligibleTests(
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(attemptLifecycleService.listEligibleTests(principal));
    }

    @GetMapping("/{testId}")
    public ResponseEntity<StudentTestDetailResponse> getTestDetail(
        @PathVariable UUID testId,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(attemptLifecycleService.getEligibleTestDetail(testId, principal));
    }

    @PostMapping("/{testId}/attempts/start")
    public ResponseEntity<AttemptSessionResponse> startOrResumeAttempt(
        @PathVariable UUID testId,
        @Valid @RequestBody StartAttemptRequest request,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        AttemptLifecycleService.StartResult result = attemptLifecycleService.startOrResumeAttempt(testId, request, principal);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.session());
    }
}
