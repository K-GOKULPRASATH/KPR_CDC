package com.kpr.pip.compiler.controller;

import com.kpr.pip.compiler.dto.request.RunCodeRequest;
import com.kpr.pip.compiler.dto.request.SubmitCodeRequest;
import com.kpr.pip.compiler.dto.response.PagedResponse;
import com.kpr.pip.compiler.dto.response.RunCodeResponse;
import com.kpr.pip.compiler.dto.response.StudentCodingProblemDetailResponse;
import com.kpr.pip.compiler.dto.response.StudentCodingProblemSummaryResponse;
import com.kpr.pip.compiler.dto.response.StudentSubmissionDetailResponse;
import com.kpr.pip.compiler.dto.response.StudentSubmissionSummaryResponse;
import com.kpr.pip.compiler.entity.ProblemDifficulty;
import com.kpr.pip.compiler.security.CompilerUserPrincipal;
import com.kpr.pip.compiler.service.CodingSubmissionService;
import com.kpr.pip.compiler.service.ProblemManagementService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Student endpoints for browsing eligible coding problems, running sample stdin, and submitting graded solutions.
 */
@RestController
@RequestMapping("/api/v1/compiler/problems")
@PreAuthorize("hasRole('STUDENT')")
public class StudentProblemController {

    private final ProblemManagementService problemService;
    private final CodingSubmissionService submissionService;

    public StudentProblemController(
        ProblemManagementService problemService,
        CodingSubmissionService submissionService
    ) {
        this.problemService = problemService;
        this.submissionService = submissionService;
    }

    @GetMapping
    public PagedResponse<StudentCodingProblemSummaryResponse> listEligibleProblems(
        @RequestParam(required = false) ProblemDifficulty difficulty,
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @AuthenticationPrincipal CompilerUserPrincipal student
    ) {
        return problemService.listStudentProblems(difficulty, search, page, size, student);
    }

    @GetMapping("/{problemId}")
    public StudentCodingProblemDetailResponse getEligibleProblemDetail(
        @PathVariable UUID problemId,
        @AuthenticationPrincipal CompilerUserPrincipal student
    ) {
        return problemService.getStudentProblemDetail(problemId, student);
    }

    @PostMapping("/{problemId}/run")
    public RunCodeResponse runSampleOrCustomInput(
        @PathVariable UUID problemId,
        @Valid @RequestBody RunCodeRequest request,
        @AuthenticationPrincipal CompilerUserPrincipal student
    ) {
        return submissionService.runAgainstProblem(problemId, request, student);
    }

    @PostMapping("/{problemId}/submit")
    @ResponseStatus(HttpStatus.CREATED)
    public StudentSubmissionDetailResponse submitSolution(
        @PathVariable UUID problemId,
        @Valid @RequestBody SubmitCodeRequest request,
        @AuthenticationPrincipal CompilerUserPrincipal student
    ) {
        return submissionService.submitProblemSolution(problemId, request, student);
    }

    @GetMapping("/{problemId}/submissions")
    public List<StudentSubmissionSummaryResponse> listMyProblemSubmissions(
        @PathVariable UUID problemId,
        @AuthenticationPrincipal CompilerUserPrincipal student
    ) {
        return submissionService.listStudentProblemSubmissions(problemId, student);
    }
}
