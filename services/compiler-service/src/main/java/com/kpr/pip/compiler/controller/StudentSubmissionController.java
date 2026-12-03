package com.kpr.pip.compiler.controller;

import com.kpr.pip.compiler.dto.response.PagedResponse;
import com.kpr.pip.compiler.dto.response.StudentSubmissionDetailResponse;
import com.kpr.pip.compiler.dto.response.StudentSubmissionSummaryResponse;
import com.kpr.pip.compiler.security.CompilerUserPrincipal;
import com.kpr.pip.compiler.service.CodingSubmissionService;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Student endpoints for inspecting personal coding submission history and masked case outcomes.
 */
@RestController
@RequestMapping("/api/v1/compiler/submissions")
@PreAuthorize("hasRole('STUDENT')")
public class StudentSubmissionController {

    private final CodingSubmissionService submissionService;

    public StudentSubmissionController(CodingSubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @GetMapping("/me")
    public PagedResponse<StudentSubmissionSummaryResponse> listMySubmissions(
        @RequestParam(required = false) UUID problemId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @AuthenticationPrincipal CompilerUserPrincipal student
    ) {
        return submissionService.listMySubmissions(problemId, page, size, student);
    }

    @GetMapping("/{submissionId}")
    public StudentSubmissionDetailResponse getMySubmissionDetail(
        @PathVariable UUID submissionId,
        @AuthenticationPrincipal CompilerUserPrincipal student
    ) {
        return submissionService.getMySubmissionDetail(submissionId, student);
    }
}
