package com.kpr.pip.aptitude.service;

import com.kpr.pip.aptitude.dto.request.AssignCandidatesRequest;
import com.kpr.pip.aptitude.dto.request.CreateTestRequest;
import com.kpr.pip.aptitude.dto.request.TestQuestionItemRequest;
import com.kpr.pip.aptitude.dto.request.UpdateTestRequest;
import com.kpr.pip.aptitude.dto.response.AdminAnswerAuditDto;
import com.kpr.pip.aptitude.dto.response.AdminAttemptSummaryResponse;
import com.kpr.pip.aptitude.dto.response.AdminProctoringReportResponse;
import com.kpr.pip.aptitude.dto.response.AdminTestDetailResponse;
import com.kpr.pip.aptitude.dto.response.AdminTestQuestionResponse;
import com.kpr.pip.aptitude.dto.response.AdminTestSummaryResponse;
import com.kpr.pip.aptitude.dto.response.PagedResponse;
import com.kpr.pip.aptitude.dto.response.ProctoringEventDto;
import com.kpr.pip.aptitude.dto.response.TestAssignmentResponse;
import com.kpr.pip.aptitude.entity.AttemptAnswer;
import com.kpr.pip.aptitude.entity.AttemptStatus;
import com.kpr.pip.aptitude.entity.Question;
import com.kpr.pip.aptitude.entity.TestAssessment;
import com.kpr.pip.aptitude.entity.TestAssignment;
import com.kpr.pip.aptitude.entity.TestAttempt;
import com.kpr.pip.aptitude.entity.TestQuestion;
import com.kpr.pip.aptitude.entity.TestStatus;
import com.kpr.pip.aptitude.exception.BusinessRuleException;
import com.kpr.pip.aptitude.exception.ConflictException;
import com.kpr.pip.aptitude.exception.FieldValidationException;
import com.kpr.pip.aptitude.exception.ForbiddenOperationException;
import com.kpr.pip.aptitude.exception.ResourceNotFoundException;
import com.kpr.pip.aptitude.repository.AttemptAnswerRepository;
import com.kpr.pip.aptitude.repository.ProctoringEventRepository;
import com.kpr.pip.aptitude.repository.QuestionRepository;
import com.kpr.pip.aptitude.repository.TestAssessmentRepository;
import com.kpr.pip.aptitude.repository.TestAssignmentRepository;
import com.kpr.pip.aptitude.repository.TestAttemptRepository;
import com.kpr.pip.aptitude.repository.TestQuestionRepository;
import com.kpr.pip.aptitude.security.AptitudeUserPrincipal;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TestManagementService {

    private final TestAssessmentRepository testRepository;
    private final QuestionRepository questionRepository;
    private final TestQuestionRepository testQuestionRepository;
    private final TestAssignmentRepository testAssignmentRepository;
    private final TestAttemptRepository testAttemptRepository;
    private final AttemptAnswerRepository attemptAnswerRepository;
    private final ProctoringEventRepository proctoringEventRepository;

    public TestManagementService(
        TestAssessmentRepository testRepository,
        QuestionRepository questionRepository,
        TestQuestionRepository testQuestionRepository,
        TestAssignmentRepository testAssignmentRepository,
        TestAttemptRepository testAttemptRepository,
        AttemptAnswerRepository attemptAnswerRepository,
        ProctoringEventRepository proctoringEventRepository
    ) {
        this.testRepository = testRepository;
        this.questionRepository = questionRepository;
        this.testQuestionRepository = testQuestionRepository;
        this.testAssignmentRepository = testAssignmentRepository;
        this.testAttemptRepository = testAttemptRepository;
        this.attemptAnswerRepository = attemptAnswerRepository;
        this.proctoringEventRepository = proctoringEventRepository;
    }

    @Transactional
    public AdminTestDetailResponse createTest(CreateTestRequest request, AptitudeUserPrincipal principal) {
        enforceDepartmentPermission(principal, request.department());
        validateWindow(request.startsAt(), request.endsAt());
        Map<UUID, Question> resolvedQuestions = loadAndValidateQuestions(request.questions());

        TestAssessment test = new TestAssessment();
        test.setTitle(request.title());
        test.setDescription(request.description());
        test.setDepartment(request.department());
        test.setTargetPassingYear(request.targetPassingYear());
        test.setAssignmentMode(request.assignmentMode());
        test.setDurationMinutes(request.durationMinutes());
        test.setGraceWindowSeconds(request.graceWindowSeconds() != null ? request.graceWindowSeconds() : 30);
        test.setMaxStrikes(request.maxStrikes() != null ? request.maxStrikes() : 3);
        test.setPassPercentage(request.passPercentage() != null ? request.passPercentage() : new BigDecimal("50.00"));
        test.setShuffleQuestions(request.shuffleQuestions());
        test.setProctoringRequired(request.proctoringRequired());
        test.setStatus(TestStatus.DRAFT);
        test.setStartsAt(request.startsAt());
        test.setEndsAt(request.endsAt());
        test.setCreatedBy(principal.getId());

        TestAssessment savedTest = testRepository.save(test);
        List<TestQuestion> attached = saveTestQuestions(savedTest, request.questions(), resolvedQuestions);
        return buildDetailResponse(savedTest, attached);
    }

    @Transactional(readOnly = true)
    public PagedResponse<AdminTestSummaryResponse> listTests(
        TestStatus status,
        String department,
        int page,
        int size,
        AptitudeUserPrincipal principal
    ) {
        String effectiveDepartment = department;
        if (principal.isDepartmentScopedStaff()) {
            if (department != null && !department.isBlank() && !principal.canManageDepartment(department)) {
                throw new ForbiddenOperationException(
                    "ACCESS_DENIED",
                    "Department staff can only view assessments for their own department (" + principal.getDepartment() + ")."
                );
            }
            effectiveDepartment = principal.getDepartment();
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Page<AdminTestSummaryResponse> pageResult = testRepository
            .findFiltered(status, effectiveDepartment, PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")))
            .map(test -> AdminTestSummaryResponse.from(
                test,
                testQuestionRepository.findByTestIdOrderByDisplayOrderAsc(test.getId()).size(),
                testAssignmentRepository.countByTestId(test.getId())
            ));
        return PagedResponse.from(pageResult);
    }

    @Transactional(readOnly = true)
    public AdminTestDetailResponse getTestDetail(UUID testId, AptitudeUserPrincipal principal) {
        TestAssessment test = findTestOrThrow(testId);
        enforceDepartmentPermission(principal, test.getDepartment());
        List<TestQuestion> questions = testQuestionRepository.findByTestIdOrderByDisplayOrderAsc(testId);
        return buildDetailResponse(test, questions);
    }

    @Transactional
    public AdminTestDetailResponse updateTest(UUID testId, UpdateTestRequest request, AptitudeUserPrincipal principal) {
        TestAssessment test = findTestOrThrow(testId);
        enforceDepartmentPermission(principal, test.getDepartment());
        enforceDepartmentPermission(principal, request.department());
        validateWindow(request.startsAt(), request.endsAt());

        List<TestQuestion> existingQuestions = testQuestionRepository.findByTestIdOrderByDisplayOrderAsc(testId);
        boolean hasAttempts = testAttemptRepository.existsByTestId(testId);
        if (hasAttempts && isStructuralChange(test, existingQuestions, request)) {
            throw new ConflictException(
                "TEST_HAS_ATTEMPTS",
                "Test Has Existing Attempts",
                "Cannot modify questions, marks, or duration after student attempts have already started."
            );
        }

        Map<UUID, Question> resolvedQuestions = loadAndValidateQuestions(request.questions());

        test.setTitle(request.title());
        test.setDescription(request.description());
        test.setDepartment(request.department());
        test.setTargetPassingYear(request.targetPassingYear());
        test.setAssignmentMode(request.assignmentMode());
        test.setDurationMinutes(request.durationMinutes());
        test.setGraceWindowSeconds(request.graceWindowSeconds() != null ? request.graceWindowSeconds() : 30);
        test.setMaxStrikes(request.maxStrikes() != null ? request.maxStrikes() : 3);
        test.setPassPercentage(request.passPercentage() != null ? request.passPercentage() : new BigDecimal("50.00"));
        test.setShuffleQuestions(request.shuffleQuestions());
        test.setProctoringRequired(request.proctoringRequired());
        test.setStartsAt(request.startsAt());
        test.setEndsAt(request.endsAt());

        TestAssessment savedTest = testRepository.save(test);
        List<TestQuestion> attached = existingQuestions;
        if (!hasAttempts) {
            testQuestionRepository.deleteByTestId(testId);
            testQuestionRepository.flush();
            attached = saveTestQuestions(savedTest, request.questions(), resolvedQuestions);
        }
        return buildDetailResponse(savedTest, attached);
    }

    @Transactional
    public AdminTestDetailResponse publishTest(UUID testId, AptitudeUserPrincipal principal) {
        TestAssessment test = findTestOrThrow(testId);
        enforceDepartmentPermission(principal, test.getDepartment());

        List<TestQuestion> attached = testQuestionRepository.findByTestIdOrderByDisplayOrderAsc(testId);
        boolean hasActiveQuestion = attached.stream().anyMatch(tq -> tq.getQuestion().isActive());
        if (!hasActiveQuestion) {
            throw new BusinessRuleException(
                "TEST_NOT_PUBLISHABLE",
                "Test Not Publishable",
                "A test must contain at least one active question before publishing."
            );
        }

        test.setStatus(TestStatus.PUBLISHED);
        return buildDetailResponse(testRepository.save(test), attached);
    }

    @Transactional
    public AdminTestDetailResponse archiveTest(UUID testId, AptitudeUserPrincipal principal) {
        TestAssessment test = findTestOrThrow(testId);
        enforceDepartmentPermission(principal, test.getDepartment());

        test.setStatus(TestStatus.ARCHIVED);
        List<TestQuestion> attached = testQuestionRepository.findByTestIdOrderByDisplayOrderAsc(testId);
        return buildDetailResponse(testRepository.save(test), attached);
    }

    @Transactional
    public TestAssignmentResponse assignCandidates(
        UUID testId,
        AssignCandidatesRequest request,
        AptitudeUserPrincipal principal
    ) {
        TestAssessment test = findTestOrThrow(testId);
        enforceDepartmentPermission(principal, test.getDepartment());

        int addedCount = 0;
        Set<String> seenInBatch = new HashSet<>();
        for (String rawEmail : request.emails()) {
            String normalized = rawEmail.trim().toLowerCase(Locale.ROOT);
            if (!seenInBatch.add(normalized)) {
                continue;
            }
            if (!testAssignmentRepository.existsByTestIdAndStudentEmailIgnoreCase(testId, normalized)) {
                TestAssignment assignment = new TestAssignment();
                assignment.setTest(test);
                assignment.setStudentEmail(normalized);
                assignment.setAssignedBy(principal.getId());
                testAssignmentRepository.save(assignment);
                addedCount++;
            }
        }

        long totalAssigned = testAssignmentRepository.countByTestId(testId);
        return new TestAssignmentResponse(testId, addedCount, totalAssigned);
    }

    @Transactional(readOnly = true)
    public PagedResponse<AdminAttemptSummaryResponse> listTestAttempts(
        UUID testId,
        AttemptStatus status,
        int page,
        int size,
        AptitudeUserPrincipal principal
    ) {
        TestAssessment test = findTestOrThrow(testId);
        enforceDepartmentPermission(principal, test.getDepartment());

        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "startedAt"));
        Page<TestAttempt> pageData = status == null
            ? testAttemptRepository.findByTestId(testId, pageable)
            : testAttemptRepository.findByTestIdAndStatus(testId, status, pageable);
        return PagedResponse.from(pageData.map(AdminAttemptSummaryResponse::from));
    }

    @Transactional(readOnly = true)
    public AdminProctoringReportResponse getAttemptReport(UUID attemptId, AptitudeUserPrincipal principal) {
        TestAttempt attempt = testAttemptRepository.findByIdWithTest(attemptId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "ATTEMPT_NOT_FOUND",
                "Attempt Not Found",
                "Attempt not found: " + attemptId
            ));

        TestAssessment test = attempt.getTest();
        enforceDepartmentPermission(principal, test.getDepartment());

        List<TestQuestion> testQuestions = testQuestionRepository.findByTestIdOrderByDisplayOrderAsc(test.getId());
        Map<UUID, AttemptAnswer> answersByQuestionId = new HashMap<>();
        for (AttemptAnswer answer : attemptAnswerRepository.findByAttemptId(attemptId)) {
            answersByQuestionId.put(answer.getQuestion().getId(), answer);
        }

        List<AdminAnswerAuditDto> answerAudit = testQuestions.stream()
            .map(tq -> {
                Question q = tq.getQuestion();
                AttemptAnswer saved = answersByQuestionId.get(q.getId());
                return new AdminAnswerAuditDto(
                    q.getId(),
                    q.getTitle(),
                    saved != null ? saved.getSelectedOptionIndex() : null,
                    q.getCorrectOptionIndex(),
                    saved != null ? saved.getIsCorrect() : null,
                    saved != null ? saved.getMarksAwarded() : null
                );
            })
            .toList();

        List<ProctoringEventDto> events = proctoringEventRepository.findByAttemptIdOrderByOccurredAtAsc(attemptId)
            .stream()
            .map(ProctoringEventDto::from)
            .toList();

        return new AdminProctoringReportResponse(
            attempt.getId(),
            test.getId(),
            test.getTitle(),
            attempt.getStudentId(),
            attempt.getStudentEmail(),
            attempt.getStudentDepartment(),
            attempt.getStudentPassingYear(),
            attempt.getStudentDesignation(),
            attempt.getStatus(),
            attempt.getStrikeCount(),
            test.getMaxStrikes(),
            attempt.getRawScore(),
            attempt.getMaxScore(),
            attempt.getPercentage(),
            attempt.isPassed(),
            attempt.getCorrectCount(),
            attempt.getWrongCount(),
            attempt.getUnansweredCount(),
            attempt.getStartedAt(),
            attempt.getExpiresAt(),
            attempt.getSubmittedAt(),
            attempt.getProctoringSummary(),
            answerAudit,
            events
        );
    }

    private TestAssessment findTestOrThrow(UUID testId) {
        return testRepository.findById(testId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "TEST_NOT_FOUND",
                "Test Not Found",
                "Assessment not found: " + testId
            ));
    }

    private static void enforceDepartmentPermission(AptitudeUserPrincipal principal, String department) {
        if (!principal.canManageDepartment(department)) {
            throw new ForbiddenOperationException(
                "ACCESS_DENIED",
                "You can only manage assessments and reports for your assigned department (" + principal.getDepartment() + ")."
            );
        }
    }

    private static void validateWindow(Instant startsAt, Instant endsAt) {
        if (startsAt != null && endsAt != null && !endsAt.isAfter(startsAt)) {
            throw new FieldValidationException("endsAt", "End timestamp must be after start timestamp.");
        }
    }

    private Map<UUID, Question> loadAndValidateQuestions(List<TestQuestionItemRequest> items) {
        Set<UUID> seenIds = new HashSet<>();
        Set<Integer> seenOrders = new HashSet<>();
        for (TestQuestionItemRequest item : items) {
            if (!seenIds.add(item.questionId())) {
                throw new FieldValidationException("questions", "Duplicate questionId in test: " + item.questionId());
            }
            if (!seenOrders.add(item.displayOrder())) {
                throw new FieldValidationException("questions", "Duplicate displayOrder in test: " + item.displayOrder());
            }
        }

        Map<UUID, Question> map = new HashMap<>();
        for (Question q : questionRepository.findAllById(seenIds)) {
            if (!q.isActive()) {
                throw new BusinessRuleException(
                    "TEST_NOT_PUBLISHABLE",
                    "Inactive Question Referenced",
                    "Inactive question cannot be attached to a test: " + q.getId()
                );
            }
            map.put(q.getId(), q);
        }

        for (UUID requestedId : seenIds) {
            if (!map.containsKey(requestedId)) {
                throw new ResourceNotFoundException(
                    "QUESTION_NOT_FOUND",
                    "Question Not Found",
                    "Question not found: " + requestedId
                );
            }
        }
        return map;
    }

    private List<TestQuestion> saveTestQuestions(
        TestAssessment test,
        List<TestQuestionItemRequest> items,
        Map<UUID, Question> resolvedQuestions
    ) {
        List<TestQuestion> entities = items.stream()
            .map(item -> new TestQuestion(
                test,
                resolvedQuestions.get(item.questionId()),
                item.displayOrder(),
                item.marksOverride()
            ))
            .toList();
        return testQuestionRepository.saveAll(entities);
    }

    private AdminTestDetailResponse buildDetailResponse(TestAssessment test, List<TestQuestion> attached) {
        long assignedCount = testAssignmentRepository.countByTestId(test.getId());
        List<AdminTestQuestionResponse> questionDtos = attached.stream()
            .map(AdminTestQuestionResponse::from)
            .toList();
        return AdminTestDetailResponse.from(test, assignedCount, questionDtos);
    }

    private static boolean isStructuralChange(
        TestAssessment existingTest,
        List<TestQuestion> existingQuestions,
        UpdateTestRequest request
    ) {
        if (!Objects.equals(existingTest.getDurationMinutes(), request.durationMinutes())) {
            return true;
        }
        if (existingQuestions.size() != request.questions().size()) {
            return true;
        }
        Map<UUID, TestQuestion> currentByQid = new HashMap<>();
        for (TestQuestion tq : existingQuestions) {
            currentByQid.put(tq.getQuestion().getId(), tq);
        }
        for (TestQuestionItemRequest reqItem : request.questions()) {
            TestQuestion current = currentByQid.get(reqItem.questionId());
            if (current == null
                || !Objects.equals(current.getDisplayOrder(), reqItem.displayOrder())
                || !Objects.equals(current.getMarksOverride(), reqItem.marksOverride())) {
                return true;
            }
        }
        return false;
    }
}
