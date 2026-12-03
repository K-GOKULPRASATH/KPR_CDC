package com.kpr.pip.compiler.service;

import com.kpr.pip.compiler.dto.request.InternalExecuteRequest;
import com.kpr.pip.compiler.dto.request.InternalTestCaseRequest;
import com.kpr.pip.compiler.dto.request.RunCodeRequest;
import com.kpr.pip.compiler.dto.request.SubmitCodeRequest;
import com.kpr.pip.compiler.dto.response.InternalExecuteResponse;
import com.kpr.pip.compiler.dto.response.PagedResponse;
import com.kpr.pip.compiler.dto.response.RunCodeResponse;
import com.kpr.pip.compiler.dto.response.StudentSubmissionCaseResultDto;
import com.kpr.pip.compiler.dto.response.StudentSubmissionDetailResponse;
import com.kpr.pip.compiler.dto.response.StudentSubmissionSummaryResponse;
import com.kpr.pip.compiler.entity.CodingProblem;
import com.kpr.pip.compiler.entity.CodingSubmission;
import com.kpr.pip.compiler.entity.CodingTestCase;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import com.kpr.pip.compiler.entity.SubmissionCaseResult;
import com.kpr.pip.compiler.entity.SubmissionVerdict;
import com.kpr.pip.compiler.exception.BusinessRuleException;
import com.kpr.pip.compiler.exception.ForbiddenOperationException;
import com.kpr.pip.compiler.exception.ResourceNotFoundException;
import com.kpr.pip.compiler.repository.CodingSubmissionRepository;
import com.kpr.pip.compiler.repository.CodingTestCaseRepository;
import com.kpr.pip.compiler.repository.SubmissionCaseResultRepository;
import com.kpr.pip.compiler.sandbox.SandboxExecutionService;
import com.kpr.pip.compiler.sandbox.SandboxExecutionService.BatchExecutionOutcome;
import com.kpr.pip.compiler.sandbox.SandboxExecutionService.CaseExecutionOutcome;
import com.kpr.pip.compiler.sandbox.SandboxExecutionService.SandboxTestCaseSpec;
import com.kpr.pip.compiler.sandbox.SandboxExecutionService.SingleRunOutcome;
import com.kpr.pip.compiler.security.CompilerUserPrincipal;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Handles stateless student code runs, graded problem submissions, submission queries,
 * and internal server-to-server execution requests while keeping DB transactions short.
 */
@Service
public class CodingSubmissionService {

    private final ProblemManagementService problemManagementService;
    private final CodingTestCaseRepository testCaseRepository;
    private final CodingSubmissionRepository submissionRepository;
    private final SubmissionCaseResultRepository caseResultRepository;
    private final SandboxExecutionService sandboxExecutionService;
    private final TransactionTemplate transactionTemplate;

    public CodingSubmissionService(
        ProblemManagementService problemManagementService,
        CodingTestCaseRepository testCaseRepository,
        CodingSubmissionRepository submissionRepository,
        SubmissionCaseResultRepository caseResultRepository,
        SandboxExecutionService sandboxExecutionService,
        TransactionTemplate transactionTemplate
    ) {
        this.problemManagementService = problemManagementService;
        this.testCaseRepository = testCaseRepository;
        this.submissionRepository = submissionRepository;
        this.caseResultRepository = caseResultRepository;
        this.sandboxExecutionService = sandboxExecutionService;
        this.transactionTemplate = transactionTemplate;
    }

    /**
     * Runs student code against custom or sample stdin without persisting any submission record.
     */
    public RunCodeResponse runAgainstProblem(
        UUID problemId,
        RunCodeRequest request,
        CompilerUserPrincipal student
    ) {
        CodingProblem problem = problemManagementService.requireEligibleStudentProblem(problemId, student);
        validateAllowedLanguage(problem, request.language());

        String effectiveStdin = request.customStdin();
        if (effectiveStdin == null) {
            List<CodingTestCase> samples = testCaseRepository
                .findByProblemIdAndSampleTrueOrderByDisplayOrderAsc(problemId);
            effectiveStdin = samples.isEmpty() ? "" : samples.getFirst().getStdinInput();
        }

        SingleRunOutcome outcome = sandboxExecutionService.executeSingle(
            request.language(),
            request.sourceCode(),
            effectiveStdin,
            problem.getTimeLimitMs()
        );

        return new RunCodeResponse(
            request.language(),
            outcome.verdict(),
            outcome.stdout(),
            outcome.stderr(),
            outcome.executionTimeMs(),
            outcome.timedOut(),
            outcome.compiled()
        );
    }

    /**
     * Compiles once and grades student code across all problem test cases, persisting results in a short transaction.
     */
    public StudentSubmissionDetailResponse submitProblemSolution(
        UUID problemId,
        SubmitCodeRequest request,
        CompilerUserPrincipal student
    ) {
        CodingProblem problem = problemManagementService.requireEligibleStudentProblem(problemId, student);
        validateAllowedLanguage(problem, request.language());

        List<CodingTestCase> orderedCases = testCaseRepository.findByProblemIdOrderByDisplayOrderAsc(problemId);
        if (orderedCases.isEmpty()) {
            throw new BusinessRuleException("PROBLEM_HAS_NO_TEST_CASES", "Problem has no configured test cases.");
        }

        List<SandboxTestCaseSpec> specs = orderedCases.stream()
            .map(tc -> new SandboxTestCaseSpec(tc.getStdinInput(), tc.getExpectedOutput()))
            .toList();

        // Execute outside any DB transaction so Hikari pool connections are never pinned during OS process runs.
        BatchExecutionOutcome batch = sandboxExecutionService.executeBatch(
            request.language(),
            request.sourceCode(),
            specs,
            problem.getTimeLimitMs(),
            true
        );

        return transactionTemplate.execute(status -> persistSubmissionAndResults(
            problem,
            request,
            student,
            orderedCases,
            batch
        ));
    }

    @Transactional(readOnly = true)
    public List<StudentSubmissionSummaryResponse> listStudentProblemSubmissions(
        UUID problemId,
        CompilerUserPrincipal student
    ) {
        problemManagementService.requireEligibleStudentProblem(problemId, student);
        return submissionRepository.findByProblemIdAndStudentIdOrderBySubmittedAtDesc(problemId, student.getId())
            .stream()
            .map(StudentSubmissionSummaryResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<StudentSubmissionSummaryResponse> listMySubmissions(
        UUID problemId,
        int page,
        int size,
        CompilerUserPrincipal student
    ) {
        Pageable pageable = PageRequest.of(Math.max(0, page), clampPageSize(size));
        Page<CodingSubmission> submissions = submissionRepository.findByStudentFiltered(
            student.getId(),
            problemId,
            pageable
        );
        return PagedResponse.from(submissions.map(StudentSubmissionSummaryResponse::from));
    }

    @Transactional(readOnly = true)
    public StudentSubmissionDetailResponse getMySubmissionDetail(
        UUID submissionId,
        CompilerUserPrincipal student
    ) {
        CodingSubmission submission = submissionRepository.findByIdWithProblem(submissionId)
            .orElseThrow(() -> new ResourceNotFoundException("Submission not found: " + submissionId));
        if (!submission.getStudentId().equals(student.getId())) {
            throw new ForbiddenOperationException("You may access only your own coding submissions.");
        }
        List<StudentSubmissionCaseResultDto> caseResults = caseResultRepository
            .findBySubmissionIdOrderByCaseOrderAsc(submissionId)
            .stream()
            .map(StudentSubmissionCaseResultDto::from)
            .toList();
        return StudentSubmissionDetailResponse.from(submission, caseResults);
    }

    /**
     * Stateless internal execution entry point used by peer microservices with `X-Internal-Api-Key`.
     */
    public InternalExecuteResponse executeInternalBatch(InternalExecuteRequest request) {
        List<SandboxTestCaseSpec> specs = request.testCases().stream()
            .map(tc -> new SandboxTestCaseSpec(tc.input(), tc.expectedOutput()))
            .toList();

        BatchExecutionOutcome batch = sandboxExecutionService.executeBatch(
            request.language(),
            request.sourceCode(),
            specs,
            request.timeoutMs(),
            true
        );

        List<InternalExecuteResponse.InternalTestCaseResult> results = batch.caseResults().stream()
            .map(outcome -> new InternalExecuteResponse.InternalTestCaseResult(
                outcome.passed(),
                outcome.stdout(),
                outcome.stderr(),
                outcome.executionTimeMs(),
                outcome.verdict()
            ))
            .toList();

        return new InternalExecuteResponse(
            UUID.randomUUID(),
            batch.overallVerdict(),
            batch.compilerStderr(),
            results
        );
    }

    private StudentSubmissionDetailResponse persistSubmissionAndResults(
        CodingProblem problem,
        SubmitCodeRequest request,
        CompilerUserPrincipal student,
        List<CodingTestCase> orderedCases,
        BatchExecutionOutcome batch
    ) {
        int totalWeight = 0;
        int earnedWeight = 0;
        int passedCount = 0;

        for (int i = 0; i < orderedCases.size(); i++) {
            int weight = orderedCases.get(i).getWeight() != null ? orderedCases.get(i).getWeight() : 1;
            totalWeight += weight;
            CaseExecutionOutcome outcome = batch.caseResults().get(i);
            if (outcome.passed()) {
                passedCount++;
                earnedWeight += weight;
            }
        }

        BigDecimal scorePercentage = totalWeight > 0
            ? BigDecimal.valueOf(earnedWeight)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(totalWeight), 2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO;

        CodingSubmission submission = new CodingSubmission();
        submission.setProblem(problem);
        submission.setStudentId(student.getId());
        submission.setStudentEmail(student.getEmail());
        submission.setStudentDepartment(student.getDepartment());
        submission.setStudentPassingYear(student.getPassingYear());
        submission.setStudentDesignation(student.getDesignation());
        submission.setLanguage(request.language());
        submission.setSourceCode(request.sourceCode());
        submission.setVerdict(batch.overallVerdict());
        submission.setPassedCases(passedCount);
        submission.setTotalCases(orderedCases.size());
        submission.setScorePercentage(scorePercentage);
        submission.setExecutionTimeMs(batch.totalDurationMs());
        submission.setCompilerStderr(batch.compilerStderr());

        CodingSubmission savedSubmission = submissionRepository.save(submission);

        List<SubmissionCaseResult> entities = new ArrayList<>(orderedCases.size());
        for (int i = 0; i < orderedCases.size(); i++) {
            CodingTestCase tc = orderedCases.get(i);
            CaseExecutionOutcome outcome = batch.caseResults().get(i);
            SubmissionCaseResult entity = new SubmissionCaseResult();
            entity.setSubmission(savedSubmission);
            entity.setTestCase(tc);
            entity.setCaseOrder(i);
            entity.setSample(tc.isSample());
            entity.setPassed(outcome.passed());
            entity.setCaseVerdict(outcome.verdict());
            entity.setExecutionTimeMs(outcome.executionTimeMs());
            entity.setActualStdout(outcome.stdout());
            entity.setStderr(outcome.stderr());
            entities.add(entity);
        }

        List<SubmissionCaseResult> savedResults = caseResultRepository.saveAll(entities);
        List<StudentSubmissionCaseResultDto> studentDtos = savedResults.stream()
            .map(StudentSubmissionCaseResultDto::from)
            .toList();

        return StudentSubmissionDetailResponse.from(savedSubmission, studentDtos);
    }

    private void validateAllowedLanguage(CodingProblem problem, ProgrammingLanguage language) {
        if (problem.getAllowedLanguages() == null || !problem.getAllowedLanguages().contains(language)) {
            throw new BusinessRuleException(
                "LANGUAGE_NOT_ALLOWED",
                "Language " + language + " is not enabled for this problem."
            );
        }
    }

    private int clampPageSize(int requested) {
        if (requested <= 0) {
            return 20;
        }
        return Math.min(requested, 100);
    }
}
