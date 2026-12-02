package com.kpr.pip.aptitude.controller;

import com.kpr.pip.aptitude.dto.request.LogProctoringEventRequest;
import com.kpr.pip.aptitude.dto.request.SaveAnswerRequest;
import com.kpr.pip.aptitude.dto.request.SubmitAttemptRequest;
import com.kpr.pip.aptitude.dto.response.AttemptResultResponse;
import com.kpr.pip.aptitude.dto.response.ProctoringEventResponse;
import com.kpr.pip.aptitude.dto.response.SaveAnswerResponse;
import com.kpr.pip.aptitude.dto.response.StudentAttemptSummaryResponse;
import com.kpr.pip.aptitude.security.AptitudeUserPrincipal;
import com.kpr.pip.aptitude.service.AttemptLifecycleService;
import com.kpr.pip.aptitude.service.ProctoringService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/aptitude/attempts")
@PreAuthorize("hasRole('STUDENT')")
public class StudentAttemptController {

    private final AttemptLifecycleService attemptLifecycleService;
    private final ProctoringService proctoringService;

    public StudentAttemptController(
        AttemptLifecycleService attemptLifecycleService,
        ProctoringService proctoringService
    ) {
        this.attemptLifecycleService = attemptLifecycleService;
        this.proctoringService = proctoringService;
    }

    @PutMapping("/{attemptId}/answers")
    public ResponseEntity<SaveAnswerResponse> saveAnswer(
        @PathVariable UUID attemptId,
        @Valid @RequestBody SaveAnswerRequest request,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(attemptLifecycleService.saveAnswer(attemptId, request, principal));
    }

    @PostMapping("/{attemptId}/proctoring-events")
    public ResponseEntity<ProctoringEventResponse> logProctoringEvent(
        @PathVariable UUID attemptId,
        @Valid @RequestBody LogProctoringEventRequest request,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        ProctoringService.EventResult result = proctoringService.logEvent(attemptId, request, principal);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.response());
    }

    @PostMapping("/{attemptId}/submit")
    public ResponseEntity<AttemptResultResponse> submitAttempt(
        @PathVariable UUID attemptId,
        @Valid @RequestBody(required = false) SubmitAttemptRequest request,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(attemptLifecycleService.submitAttempt(attemptId, request, principal));
    }

    @GetMapping("/{attemptId}/result")
    public ResponseEntity<AttemptResultResponse> getResult(
        @PathVariable UUID attemptId,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(attemptLifecycleService.getResult(attemptId, principal));
    }

    @GetMapping("/me")
    public ResponseEntity<List<StudentAttemptSummaryResponse>> listMyAttempts(
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.ok(attemptLifecycleService.listMyAttempts(principal));
    }
}
