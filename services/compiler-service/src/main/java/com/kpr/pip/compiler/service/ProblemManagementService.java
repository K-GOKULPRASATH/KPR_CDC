package com.kpr.pip.compiler.service;

import com.kpr.pip.compiler.dto.request.CreateCodingProblemRequest;
import com.kpr.pip.compiler.dto.request.UpdateCodingProblemRequest;
import com.kpr.pip.compiler.dto.request.UpsertTestCaseRequest;
import com.kpr.pip.compiler.dto.response.AdminCodingProblemDetailResponse;
import com.kpr.pip.compiler.dto.response.AdminCodingProblemSummaryResponse;
import com.kpr.pip.compiler.dto.response.AdminSubmissionCaseResultDto;
import com.kpr.pip.compiler.dto.response.AdminSubmissionDetailResponse;
import com.kpr.pip.compiler.dto.response.AdminSubmissionSummaryResponse;
import com.kpr.pip.compiler.dto.response.AdminTestCaseResponse;
import com.kpr.pip.compiler.dto.response.PagedResponse;
import com.kpr.pip.compiler.dto.response.StudentCodingProblemDetailResponse;
import com.kpr.pip.compiler.dto.response.StudentCodingProblemSummaryResponse;
import com.kpr.pip.compiler.dto.response.StudentSampleTestCaseDto;
import com.kpr.pip.compiler.entity.CodingProblem;
import com.kpr.pip.compiler.entity.CodingSubmission;
import com.kpr.pip.compiler.entity.CodingTestCase;
import com.kpr.pip.compiler.entity.ProblemDifficulty;
import com.kpr.pip.compiler.entity.ProblemStatus;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import com.kpr.pip.compiler.entity.SubmissionVerdict;
import com.kpr.pip.compiler.exception.BusinessRuleException;
import com.kpr.pip.compiler.exception.ConflictException;
import com.kpr.pip.compiler.exception.FieldValidationException;
import com.kpr.pip.compiler.exception.ForbiddenOperationException;
import com.kpr.pip.compiler.exception.ResourceNotFoundException;
import com.kpr.pip.compiler.repository.CodingProblemRepository;
import com.kpr.pip.compiler.repository.CodingSubmissionRepository;
import com.kpr.pip.compiler.repository.CodingTestCaseRepository;
import com.kpr.pip.compiler.repository.SubmissionCaseResultRepository;
import com.kpr.pip.compiler.security.CompilerUserPrincipal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages coding problem lifecycle, test-case curation, department RBAC, and student catalog visibility.
 */
@Service
public class ProblemManagementService {

    private final CodingProblemRepository problemRepository;
    private final CodingTestCaseRepository testCaseRepository;
    private final CodingSubmissionRepository submissionRepository;
    private final SubmissionCaseResultRepository caseResultRepository;

    public ProblemManagementService(
        CodingProblemRepository problemRepository,
        CodingTestCaseRepository testCaseRepository,
        CodingSubmissionRepository submissionRepository,
        SubmissionCaseResultRepository caseResultRepository
    ) {
        this.problemRepository = problemRepository;
        this.testCaseRepository = testCaseRepository;
        this.submissionRepository = submissionRepository;
        this.caseResultRepository = caseResultRepository;
    }

    @Transactional
    public AdminCodingProblemDetailResponse createProblem(
        CreateCodingProblemRequest request,
        CompilerUserPrincipal principal
    ) {
        String normalizedDept = resolveAndAuthorizeTargetDepartment(request.department(), principal);
        String resolvedSlug = resolveUniqueSlug(request.slug(), request.title(), null);

        CodingProblem problem = new CodingProblem();
        problem.setCreatedBy(principal.getId());
        problem.setStatus(ProblemStatus.DRAFT);
        problem.setActive(true);
        applyProblemFields(
            problem,
            request.title(),
            resolvedSlug,
            request.statement(),
            request.difficulty(),
            normalizedDept,
            request.targetPassingYear(),
            request.allowedLanguages(),
            request.starterCode(),
            request.timeLimitMs(),
            request.memoryLimitMb()
        );

        CodingProblem savedProblem = problemRepository.save(problem);
        List<CodingTestCase> savedCases = saveReplacementTestCases(savedProblem, request.testCases());
        return AdminCodingProblemDetailResponse.from(
            savedProblem,
            savedCases.stream().map(AdminTestCaseResponse::from).toList()
        );
    }

    @Transactional(readOnly = true)
    public PagedResponse<AdminCodingProblemSummaryResponse> listAdminProblems(
        ProblemStatus status,
        ProblemDifficulty difficulty,
        String department,
        Boolean active,
        int page,
        int size,
        CompilerUserPrincipal principal
    ) {
        String effectiveDepartment = principal.isDepartmentScopedStaff()
            ? principal.getDepartment()
            : normalizeFilter(department);

        Pageable pageable = PageRequest.of(
            Math.max(0, page),
            clampPageSize(size),
            Sort.by(Sort.Direction.DESC, "updatedAt")
        );

        Page<CodingProblem> problemsPage = problemRepository.findAdminFiltered(
            status,
            difficulty,
            effectiveDepartment,
            active,
            pageable
        );

        Page<AdminCodingProblemSummaryResponse> mapped = problemsPage.map(problem -> {
            UUID pid = problem.getId();
            return AdminCodingProblemSummaryResponse.from(
                problem,
                testCaseRepository.countByProblemIdAndSampleTrue(pid),
                testCaseRepository.countByProblemIdAndSampleFalse(pid),
                submissionRepository.countByProblemId(pid),
                submissionRepository.countByProblemIdAndVerdict(pid, SubmissionVerdict.ACCEPTED)
            );
        });
        return PagedResponse.from(mapped);
    }

    @Transactional(readOnly = true)
    public AdminCodingProblemDetailResponse getAdminProblem(UUID problemId, CompilerUserPrincipal principal) {
        CodingProblem problem = findProblemAndAuthorizeManagement(problemId, principal);
        List<AdminTestCaseResponse> cases = testCaseRepository.findByProblemIdOrderByDisplayOrderAsc(problemId)
            .stream()
            .map(AdminTestCaseResponse::from)
            .toList();
        return AdminCodingProblemDetailResponse.from(problem, cases);
    }

    @Transactional
    public AdminCodingProblemDetailResponse updateProblem(
        UUID problemId,
        UpdateCodingProblemRequest request,
        CompilerUserPrincipal principal
    ) {
        CodingProblem problem = findProblemAndAuthorizeManagement(problemId, principal);
        String normalizedDept = resolveAndAuthorizeTargetDepartment(request.department(), principal);
        String resolvedSlug = resolveUniqueSlug(request.slug(), request.title(), problemId);

        if (problem.getStatus() == ProblemStatus.PUBLISHED) {
            validatePublishCaseCounts(request.testCases());
        }

        applyProblemFields(
            problem,
            request.title(),
            resolvedSlug,
            request.statement(),
            request.difficulty(),
            normalizedDept,
            request.targetPassingYear(),
            request.allowedLanguages(),
            request.starterCode(),
            request.timeLimitMs(),
            request.memoryLimitMb()
        );

        CodingProblem updated = problemRepository.save(problem);
        testCaseRepository.deleteByProblemId(problemId);
        testCaseRepository.flush();
        List<CodingTestCase> savedCases = saveReplacementTestCases(updated, request.testCases());

        return AdminCodingProblemDetailResponse.from(
            updated,
            savedCases.stream().map(AdminTestCaseResponse::from).toList()
        );
    }

    @Transactional
    public AdminCodingProblemDetailResponse publishProblem(UUID problemId, CompilerUserPrincipal principal) {
        CodingProblem problem = findProblemAndAuthorizeManagement(problemId, principal);
        if (problem.getStatus() == ProblemStatus.ARCHIVED) {
            throw new BusinessRuleException(
                "ARCHIVED_PROBLEM_IMMUTABLE",
                "Archived problems cannot be re-published."
            );
        }

        long sampleCount = testCaseRepository.countByProblemIdAndSampleTrue(problemId);
        long hiddenCount = testCaseRepository.countByProblemIdAndSampleFalse(problemId);
        if (sampleCount < 1 || hiddenCount < 1) {
            throw new BusinessRuleException(
                "INSUFFICIENT_TEST_CASES_FOR_PUBLISH",
                "Publishing requires at least 1 sample test case and at least 1 hidden test case."
            );
        }

        problem.setStatus(ProblemStatus.PUBLISHED);
        problem.setActive(true);
        CodingProblem saved = problemRepository.save(problem);
        List<AdminTestCaseResponse> cases = testCaseRepository.findByProblemIdOrderByDisplayOrderAsc(problemId)
            .stream()
            .map(AdminTestCaseResponse::from)
            .toList();
        return AdminCodingProblemDetailResponse.from(saved, cases);
    }

    @Transactional
    public AdminCodingProblemDetailResponse archiveProblem(UUID problemId, CompilerUserPrincipal principal) {
        CodingProblem problem = findProblemAndAuthorizeManagement(problemId, principal);
        problem.setStatus(ProblemStatus.ARCHIVED);
        problem.setActive(false);
        CodingProblem saved = problemRepository.save(problem);
        List<AdminTestCaseResponse> cases = testCaseRepository.findByProblemIdOrderByDisplayOrderAsc(problemId)
            .stream()
            .map(AdminTestCaseResponse::from)
            .toList();
        return AdminCodingProblemDetailResponse.from(saved, cases);
    }

    @Transactional(readOnly = true)
    public PagedResponse<AdminSubmissionSummaryResponse> listProblemSubmissions(
        UUID problemId,
        SubmissionVerdict verdict,
        ProgrammingLanguage language,
        String department,
        Integer passingYear,
        int page,
        int size,
        CompilerUserPrincipal principal
    ) {
        findProblemAndAuthorizeManagement(problemId, principal);
        String effectiveDepartment = principal.isDepartmentScopedStaff()
            ? principal.getDepartment()
            : normalizeFilter(department);

        Pageable pageable = PageRequest.of(
            Math.max(0, page),
            clampPageSize(size),
            Sort.by(Sort.Direction.DESC, "submittedAt")
        );

        Page<CodingSubmission> submissions = submissionRepository.findAdminByProblemFiltered(
            problemId,
            verdict,
            language,
            effectiveDepartment,
            passingYear,
            pageable
        );
        return PagedResponse.from(submissions.map(AdminSubmissionSummaryResponse::from));
    }

    @Transactional(readOnly = true)
    public AdminSubmissionDetailResponse getAdminSubmissionDetail(
        UUID submissionId,
        CompilerUserPrincipal principal
    ) {
        CodingSubmission submission = submissionRepository.findByIdWithProblem(submissionId)
            .orElseThrow(() -> new ResourceNotFoundException("Submission not found: " + submissionId));
        if (!principal.canManageDepartment(submission.getProblem().getDepartment())) {
            throw new ForbiddenOperationException(
                "You are not authorized to inspect submissions for department '"
                    + submission.getProblem().getDepartment() + "'."
            );
        }
        List<AdminSubmissionCaseResultDto> caseResults = caseResultRepository
            .findBySubmissionIdOrderByCaseOrderAsc(submissionId)
            .stream()
            .map(AdminSubmissionCaseResultDto::from)
            .toList();
        return AdminSubmissionDetailResponse.from(submission, caseResults);
    }

    @Transactional(readOnly = true)
    public PagedResponse<StudentCodingProblemSummaryResponse> listStudentProblems(
        ProblemDifficulty difficulty,
        String search,
        int page,
        int size,
        CompilerUserPrincipal student
    ) {
        Pageable pageable = PageRequest.of(
            Math.max(0, page),
            clampPageSize(size),
            Sort.by(Sort.Direction.DESC, "updatedAt")
        );
        Page<CodingProblem> eligible = problemRepository.findEligibleForStudent(
            student.getDepartment(),
            student.getPassingYear(),
            difficulty,
            normalizeFilter(search),
            pageable
        );
        return PagedResponse.from(eligible.map(StudentCodingProblemSummaryResponse::from));
    }

    @Transactional(readOnly = true)
    public StudentCodingProblemDetailResponse getStudentProblemDetail(
        UUID problemId,
        CompilerUserPrincipal student
    ) {
        CodingProblem problem = requireEligibleStudentProblem(problemId, student);
        List<StudentSampleTestCaseDto> samples = testCaseRepository
            .findByProblemIdAndSampleTrueOrderByDisplayOrderAsc(problemId)
            .stream()
            .map(StudentSampleTestCaseDto::from)
            .toList();
        return StudentCodingProblemDetailResponse.from(problem, samples);
    }

    /**
     * Loads a problem and verifies student status and cohort eligibility `(department, targetPassingYear)`.
     */
    @Transactional(readOnly = true)
    public CodingProblem requireEligibleStudentProblem(UUID problemId, CompilerUserPrincipal student) {
        CodingProblem problem = problemRepository.findById(problemId)
            .orElseThrow(() -> new ResourceNotFoundException("Coding problem not found: " + problemId));
        if (!problem.isActive() || problem.getStatus() != ProblemStatus.PUBLISHED) {
            throw new ResourceNotFoundException("Coding problem is not available: " + problemId);
        }
        if (!isStudentEligibleForProblem(problem, student)) {
            throw new ForbiddenOperationException(
                "This coding problem is restricted to a different department or graduating cohort."
            );
        }
        return problem;
    }

    private boolean isStudentEligibleForProblem(CodingProblem problem, CompilerUserPrincipal student) {
        String problemDept = problem.getDepartment();
        boolean deptMatch = "ALL".equalsIgnoreCase(problemDept)
            || (student.getDepartment() != null && problemDept.equalsIgnoreCase(student.getDepartment()));
        if (!deptMatch) {
            return false;
        }
        Integer targetYear = problem.getTargetPassingYear();
        if (targetYear == null) {
            return true;
        }
        return student.getPassingYear() != null && targetYear.equals(student.getPassingYear());
    }

    private CodingProblem findProblemAndAuthorizeManagement(UUID problemId, CompilerUserPrincipal principal) {
        CodingProblem problem = problemRepository.findById(problemId)
            .orElseThrow(() -> new ResourceNotFoundException("Coding problem not found: " + problemId));
        if (!principal.canManageDepartment(problem.getDepartment())) {
            throw new ForbiddenOperationException(
                "Department-scoped staff can manage only problems belonging to department '"
                    + principal.getDepartment() + "'."
            );
        }
        return problem;
    }

    private String resolveAndAuthorizeTargetDepartment(String requestedDepartment, CompilerUserPrincipal principal) {
        if (requestedDepartment == null || requestedDepartment.isBlank()) {
            throw new FieldValidationException("department", "Department is required.");
        }
        String trimmed = requestedDepartment.trim();
        String normalized = "ALL".equalsIgnoreCase(trimmed) ? "ALL" : trimmed;
        if (!principal.canManageDepartment(normalized)) {
            throw new ForbiddenOperationException(
                "You can manage problems only for department '" + principal.getDepartment() + "'."
            );
        }
        return normalized;
    }

    private void applyProblemFields(
        CodingProblem problem,
        String title,
        String slug,
        String statement,
        ProblemDifficulty difficulty,
        String department,
        Integer targetPassingYear,
        List<ProgrammingLanguage> allowedLanguages,
        Map<ProgrammingLanguage, String> starterCode,
        Integer timeLimitMs,
        Integer memoryLimitMb
    ) {
        List<ProgrammingLanguage> uniqueLangs = allowedLanguages.stream().distinct().toList();
        if (uniqueLangs.isEmpty()) {
            throw new FieldValidationException("allowedLanguages", "At least one allowed language is required.");
        }

        EnumMap<ProgrammingLanguage, String> filteredStarter = new EnumMap<>(ProgrammingLanguage.class);
        if (starterCode != null) {
            for (ProgrammingLanguage lang : uniqueLangs) {
                String template = starterCode.get(lang);
                if (template != null && !template.isEmpty()) {
                    filteredStarter.put(lang, template);
                }
            }
        }

        problem.setTitle(title);
        problem.setSlug(slug);
        problem.setStatement(statement);
        problem.setDifficulty(difficulty);
        problem.setDepartment(department);
        problem.setTargetPassingYear(targetPassingYear);
        problem.setAllowedLanguages(new ArrayList<>(uniqueLangs));
        problem.setStarterCode(filteredStarter);
        problem.setTimeLimitMs(timeLimitMs != null ? timeLimitMs : 3000);
        problem.setMemoryLimitMb(memoryLimitMb != null ? memoryLimitMb : 256);
    }

    private List<CodingTestCase> saveReplacementTestCases(
        CodingProblem problem,
        List<UpsertTestCaseRequest> requests
    ) {
        if (requests == null || requests.isEmpty()) {
            throw new FieldValidationException("testCases", "At least one test case is required.");
        }

        Set<Integer> seenOrders = new HashSet<>();
        List<CodingTestCase> entities = new ArrayList<>(requests.size());
        for (UpsertTestCaseRequest req : requests) {
            if (!seenOrders.add(req.displayOrder())) {
                throw new FieldValidationException(
                    "testCases",
                    "Duplicate displayOrder detected: " + req.displayOrder()
                );
            }
            CodingTestCase tc = new CodingTestCase();
            tc.setProblem(problem);
            tc.setDisplayOrder(req.displayOrder());
            tc.setStdinInput(req.stdinInput());
            tc.setExpectedOutput(req.expectedOutput());
            tc.setSample(req.isSample());
            tc.setExplanation(req.explanation());
            tc.setWeight(req.weight() != null ? req.weight() : 1);
            entities.add(tc);
        }
        return testCaseRepository.saveAll(entities);
    }

    private void validatePublishCaseCounts(List<UpsertTestCaseRequest> requests) {
        long samples = requests.stream().filter(UpsertTestCaseRequest::isSample).count();
        long hidden = requests.size() - samples;
        if (samples < 1 || hidden < 1) {
            throw new BusinessRuleException(
                "INSUFFICIENT_TEST_CASES_FOR_PUBLISH",
                "Published problems must retain at least 1 sample test case and at least 1 hidden test case."
            );
        }
    }

    private String resolveUniqueSlug(String requestedSlug, String title, UUID existingId) {
        if (requestedSlug != null && !requestedSlug.isBlank()) {
            String candidate = requestedSlug.trim().toLowerCase(Locale.ROOT);
            boolean exists = existingId == null
                ? problemRepository.existsBySlugIgnoreCase(candidate)
                : problemRepository.existsBySlugIgnoreCaseAndIdNot(candidate, existingId);
            if (exists) {
                throw new ConflictException("A coding problem with slug '" + candidate + "' already exists.");
            }
            return candidate;
        }

        String base = slugifyTitle(title);
        String candidate = base;
        int suffix = 2;
        while (existingId == null
            ? problemRepository.existsBySlugIgnoreCase(candidate)
            : problemRepository.existsBySlugIgnoreCaseAndIdNot(candidate, existingId)) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    private String slugifyTitle(String title) {
        String raw = title.toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("^-+|-+$", "");
        if (raw.isEmpty()) {
            return "coding-problem";
        }
        return raw.length() > 100 ? raw.substring(0, 100).replaceAll("-+$", "") : raw;
    }

    private String normalizeFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private int clampPageSize(int requested) {
        if (requested <= 0) {
            return 20;
        }
        return Math.min(requested, 100);
    }
}
