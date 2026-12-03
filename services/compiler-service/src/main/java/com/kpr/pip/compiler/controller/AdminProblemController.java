package com.kpr.pip.compiler.controller;

import com.kpr.pip.compiler.dto.request.CreateCodingProblemRequest;
import com.kpr.pip.compiler.dto.request.UpdateCodingProblemRequest;
import com.kpr.pip.compiler.dto.response.AdminCodingProblemDetailResponse;
import com.kpr.pip.compiler.dto.response.AdminCodingProblemSummaryResponse;
import com.kpr.pip.compiler.dto.response.AdminSubmissionDetailResponse;
import com.kpr.pip.compiler.dto.response.AdminSubmissionSummaryResponse;
import com.kpr.pip.compiler.dto.response.PagedResponse;
import com.kpr.pip.compiler.entity.ProblemDifficulty;
import com.kpr.pip.compiler.entity.ProblemStatus;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import com.kpr.pip.compiler.entity.SubmissionVerdict;
import com.kpr.pip.compiler.security.CompilerUserPrincipal;
import com.kpr.pip.compiler.service.ProblemManagementService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Staff and admin endpoints for coding problem authoring and submission review.
 */
@RestController
@RequestMapping("/api/v1/compiler/admin")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class AdminProblemController {

    private final ProblemManagementService problemService;

    public AdminProblemController(ProblemManagementService problemService) {
        this.problemService = problemService;
    }

    @PostMapping("/problems")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminCodingProblemDetailResponse createProblem(
        @Valid @RequestBody CreateCodingProblemRequest request,
        @AuthenticationPrincipal CompilerUserPrincipal principal
    ) {
        return problemService.createProblem(request, principal);
    }

    @GetMapping("/problems")
    public PagedResponse<AdminCodingProblemSummaryResponse> listProblems(
        @RequestParam(required = false) ProblemStatus status,
        @RequestParam(required = false) ProblemDifficulty difficulty,
        @RequestParam(required = false) String department,
        @RequestParam(required = false) Boolean active,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @AuthenticationPrincipal CompilerUserPrincipal principal
    ) {
        return problemService.listAdminProblems(status, difficulty, department, active, page, size, principal);
    }

    @GetMapping("/problems/{problemId}")
    public AdminCodingProblemDetailResponse getProblem(
        @PathVariable UUID problemId,
        @AuthenticationPrincipal CompilerUserPrincipal principal
    ) {
        return problemService.getAdminProblem(problemId, principal);
    }

    @PutMapping("/problems/{problemId}")
    public AdminCodingProblemDetailResponse updateProblem(
        @PathVariable UUID problemId,
        @Valid @RequestBody UpdateCodingProblemRequest request,
        @AuthenticationPrincipal CompilerUserPrincipal principal
    ) {
        return problemService.updateProblem(problemId, request, principal);
    }

    @PostMapping("/problems/{problemId}/publish")
    public AdminCodingProblemDetailResponse publishProblem(
        @PathVariable UUID problemId,
        @AuthenticationPrincipal CompilerUserPrincipal principal
    ) {
        return problemService.publishProblem(problemId, principal);
    }

    @PostMapping("/problems/{problemId}/archive")
    public AdminCodingProblemDetailResponse archiveProblem(
        @PathVariable UUID problemId,
        @AuthenticationPrincipal CompilerUserPrincipal principal
    ) {
        return problemService.archiveProblem(problemId, principal);
    }

    @GetMapping("/problems/{problemId}/submissions")
    public PagedResponse<AdminSubmissionSummaryResponse> listProblemSubmissions(
        @PathVariable UUID problemId,
        @RequestParam(required = false) SubmissionVerdict verdict,
        @RequestParam(required = false) ProgrammingLanguage language,
        @RequestParam(required = false) String department,
        @RequestParam(required = false) Integer passingYear,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @AuthenticationPrincipal CompilerUserPrincipal principal
    ) {
        return problemService.listProblemSubmissions(
            problemId,
            verdict,
            language,
            department,
            passingYear,
            page,
            size,
            principal
        );
    }

    @GetMapping("/submissions/{submissionId}")
    public AdminSubmissionDetailResponse getSubmissionDetail(
        @PathVariable UUID submissionId,
        @AuthenticationPrincipal CompilerUserPrincipal principal
    ) {
        return problemService.getAdminSubmissionDetail(submissionId, principal);
    }
}
