package com.kpr.pip.aptitude.service;

import com.kpr.pip.aptitude.dto.request.SaveAnswerRequest;
import com.kpr.pip.aptitude.dto.request.StartAttemptRequest;
import com.kpr.pip.aptitude.dto.request.SubmitAttemptRequest;
import com.kpr.pip.aptitude.dto.response.AttemptResultResponse;
import com.kpr.pip.aptitude.dto.response.AttemptSessionResponse;
import com.kpr.pip.aptitude.dto.response.SaveAnswerResponse;
import com.kpr.pip.aptitude.dto.response.SavedAnswerDto;
import com.kpr.pip.aptitude.dto.response.StudentAttemptSummaryResponse;
import com.kpr.pip.aptitude.dto.response.StudentQuestionDto;
import com.kpr.pip.aptitude.dto.response.StudentTestDetailResponse;
import com.kpr.pip.aptitude.dto.response.StudentTestListItemResponse;
import com.kpr.pip.aptitude.entity.AssignmentMode;
import com.kpr.pip.aptitude.entity.AttemptAnswer;
import com.kpr.pip.aptitude.entity.AttemptStatus;
import com.kpr.pip.aptitude.entity.Question;
import com.kpr.pip.aptitude.entity.TestAssessment;
import com.kpr.pip.aptitude.entity.TestAttempt;
import com.kpr.pip.aptitude.entity.TestQuestion;
import com.kpr.pip.aptitude.entity.TestStatus;
import com.kpr.pip.aptitude.exception.BusinessRuleException;
import com.kpr.pip.aptitude.exception.ConflictException;
import com.kpr.pip.aptitude.exception.ForbiddenOperationException;
import com.kpr.pip.aptitude.exception.ResourceNotFoundException;
import com.kpr.pip.aptitude.repository.AttemptAnswerRepository;
import com.kpr.pip.aptitude.repository.TestAssessmentRepository;
import com.kpr.pip.aptitude.repository.TestAssignmentRepository;
import com.kpr.pip.aptitude.repository.TestAttemptRepository;
import com.kpr.pip.aptitude.repository.TestQuestionRepository;
import com.kpr.pip.aptitude.security.AptitudeUserPrincipal;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttemptLifecycleService {

    public record StartResult(AttemptSessionResponse session, boolean created) {
    }

    private final TestAssessmentRepository testRepository;
    private final TestQuestionRepository testQuestionRepository;
    private final TestAssignmentRepository testAssignmentRepository;
    private final TestAttemptRepository testAttemptRepository;
    private final AttemptAnswerRepository attemptAnswerRepository;
    private final AttemptScoringHelper scoringHelper;

    public AttemptLifecycleService(
        TestAssessmentRepository testRepository,
        TestQuestionRepository testQuestionRepository,
        TestAssignmentRepository testAssignmentRepository,
        TestAttemptRepository testAttemptRepository,
        AttemptAnswerRepository attemptAnswerRepository,
        AttemptScoringHelper scoringHelper
    ) {
        this.testRepository = testRepository;
        this.testQuestionRepository = testQuestionRepository;
        this.testAssignmentRepository = testAssignmentRepository;
        this.testAttemptRepository = testAttemptRepository;
        this.attemptAnswerRepository = attemptAnswerRepository;
        this.scoringHelper = scoringHelper;
    }

    @Transactional(readOnly = true)
    public List<StudentTestListItemResponse> listEligibleTests(AptitudeUserPrincipal student) {
        List<TestAssessment> published = testRepository.findByStatusOrderByCreatedAtDesc(TestStatus.PUBLISHED);
        return published.stream()
            .filter(test -> isStudentEligible(test, student))
            .map(test -> {
                List<TestQuestion> questions = testQuestionRepository.findByTestIdOrderByDisplayOrderAsc(test.getId());
                BigDecimal totalMarks = computeTotalMarks(questions);
                Optional<TestAttempt> existingAttempt = testAttemptRepository
                    .findByTestIdAndStudentId(test.getId(), student.getId());
                return new StudentTestListItemResponse(
                    test.getId(),
                    test.getTitle(),
                    test.getDescription(),
                    test.getDepartment(),
                    test.getTargetPassingYear(),
                    test.getDurationMinutes(),
                    test.getMaxStrikes(),
                    test.isProctoringRequired(),
                    questions.size(),
                    totalMarks,
                    test.getStartsAt(),
                    test.getEndsAt(),
                    existingAttempt.map(TestAttempt::getId).orElse(null),
                    existingAttempt.map(TestAttempt::getStatus).orElse(null)
                );
            })
            .toList();
    }

    @Transactional(readOnly = true)
    public StudentTestDetailResponse getEligibleTestDetail(UUID testId, AptitudeUserPrincipal student) {
        TestAssessment test = findTestOrThrow(testId);
        if (test.getStatus() != TestStatus.PUBLISHED) {
            throw new BusinessRuleException(
                "TEST_NOT_ACTIVE",
                "Test Not Active",
                "This assessment is not currently published."
            );
        }
        if (!isStudentEligible(test, student)) {
            throw new ForbiddenOperationException(
                "TEST_NOT_ASSIGNED",
                "You are not assigned to this assessment."
            );
        }

        List<TestQuestion> questions = testQuestionRepository.findByTestIdOrderByDisplayOrderAsc(testId);
        Optional<TestAttempt> existingAttempt = testAttemptRepository.findByTestIdAndStudentId(testId, student.getId());

        return new StudentTestDetailResponse(
            test.getId(),
            test.getTitle(),
            test.getDescription(),
            test.getDepartment(),
            test.getTargetPassingYear(),
            test.getDurationMinutes(),
            test.getGraceWindowSeconds(),
            test.getMaxStrikes(),
            test.getPassPercentage(),
            test.isProctoringRequired(),
            questions.size(),
            computeTotalMarks(questions),
            test.getStartsAt(),
            test.getEndsAt(),
            existingAttempt.map(TestAttempt::getId).orElse(null),
            existingAttempt.map(TestAttempt::getStatus).orElse(null)
        );
    }

    @Transactional(noRollbackFor = ConflictException.class)
    public StartResult startOrResumeAttempt(
        UUID testId,
        StartAttemptRequest request,
        AptitudeUserPrincipal student
    ) {
        TestAssessment test = findTestOrThrow(testId);
        if (!isStudentEligible(test, student)) {
            throw new ForbiddenOperationException(
                "TEST_NOT_ASSIGNED",
                "You are not assigned to this assessment."
            );
        }

        Optional<TestAttempt> existingOpt = testAttemptRepository.findByTestIdAndStudentId(testId, student.getId());
        Instant now = Instant.now();

        if (existingOpt.isPresent()) {
            TestAttempt existing = existingOpt.get();
            if (existing.getStatus() != AttemptStatus.IN_PROGRESS) {
                throw new ConflictException(
                    "ATTEMPT_ALREADY_FINALIZED",
                    "Attempt Already Finalized",
                    "You have already completed this assessment."
                );
            }

            Instant hardDeadline = existing.getExpiresAt().plusSeconds(test.getGraceWindowSeconds());
            if (now.isAfter(hardDeadline)) {
                scoringHelper.finalizeAndScore(
                    existing,
                    AttemptStatus.TIMED_OUT,
                    now,
                    false,
                    "Timer expired before attempt resume"
                );
                throw new ConflictException(
                    "ATTEMPT_EXPIRED",
                    "Attempt Expired",
                    "The exam duration has already expired and your saved answers were submitted."
                );
            }

            return new StartResult(buildSessionResponse(existing, now), false);
        }

        validateTestActiveWindow(test, now);

        if (test.isProctoringRequired() && (!request.systemCheckPassed() || !request.roomScanPassed())) {
            throw new BusinessRuleException(
                "PROCTORING_PRECHECK_INCOMPLETE",
                "Proctoring Pre-Check Incomplete",
                "System check and room scan must pass before starting this proctored assessment."
            );
        }

        TestAttempt attempt = new TestAttempt();
        attempt.setTest(test);
        attempt.setStudentId(student.getId());
        attempt.setStudentEmail(student.getEmail());
        attempt.setStudentDepartment(student.getDepartment());
        attempt.setStudentPassingYear(student.getPassingYear());
        attempt.setStudentDesignation(student.getDesignation());
        attempt.setStatus(AttemptStatus.IN_PROGRESS);
        attempt.setConsentAcceptedAt(now);
        attempt.setSystemCheckPassed(request.systemCheckPassed());
        attempt.setRoomScanPassed(request.roomScanPassed());
        attempt.setStartedAt(now);
        attempt.setExpiresAt(now.plusSeconds(test.getDurationMinutes() * 60L));
        attempt.setStrikeCount(0);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("strikeBreakdown", new LinkedHashMap<String, Integer>());
        summary.put("totalWarnings", 0);
        summary.put("submittedWithinGrace", false);
        attempt.setProctoringSummary(summary);

        TestAttempt saved = testAttemptRepository.save(attempt);
        return new StartResult(buildSessionResponse(saved, now), true);
    }

    @Transactional(noRollbackFor = ConflictException.class)
    public SaveAnswerResponse saveAnswer(
        UUID attemptId,
        SaveAnswerRequest request,
        AptitudeUserPrincipal student
    ) {
        TestAttempt attempt = testAttemptRepository.findByIdForUpdate(attemptId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "ATTEMPT_NOT_FOUND",
                "Attempt Not Found",
                "Attempt not found: " + attemptId
            ));
        enforceOwnership(attempt, student);

        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            throw new ConflictException(
                "ATTEMPT_NOT_IN_PROGRESS",
                "Attempt Not In Progress",
                "Answers cannot be modified once an attempt is finalized."
            );
        }

        TestAssessment test = attempt.getTest();
        Instant now = Instant.now();
        Instant hardDeadline = attempt.getExpiresAt().plusSeconds(test.getGraceWindowSeconds());
        if (now.isAfter(hardDeadline)) {
            scoringHelper.finalizeAndScore(
                attempt,
                AttemptStatus.TIMED_OUT,
                now,
                false,
                "Timer expired before answer save"
            );
            throw new ConflictException(
                "ATTEMPT_EXPIRED",
                "Attempt Expired",
                "The exam duration has expired and your attempt has been finalized."
            );
        }

        TestQuestion testQuestion = findTestQuestionOrThrow(test.getId(), request.questionId());
        Question question = testQuestion.getQuestion();
        validateSelectedOption(question, request.selectedOptionIndex());

        AttemptAnswer answer = upsertAnswer(attempt, question, request.selectedOptionIndex(), now);
        long remainingSeconds = Math.max(0L, Duration.between(now, attempt.getExpiresAt()).getSeconds());

        return new SaveAnswerResponse(
            attemptId,
            question.getId(),
            answer.getSelectedOptionIndex(),
            answer.getAnsweredAt(),
            remainingSeconds
        );
    }

    @Transactional
    public AttemptResultResponse submitAttempt(
        UUID attemptId,
        SubmitAttemptRequest request,
        AptitudeUserPrincipal student
    ) {
        TestAttempt attempt = testAttemptRepository.findByIdForUpdate(attemptId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "ATTEMPT_NOT_FOUND",
                "Attempt Not Found",
                "Attempt not found: " + attemptId
            ));
        enforceOwnership(attempt, student);

        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            return AttemptResultResponse.from(attempt);
        }

        TestAssessment test = attempt.getTest();
        Instant now = Instant.now();
        Instant hardDeadline = attempt.getExpiresAt().plusSeconds(test.getGraceWindowSeconds());

        if (!now.isAfter(hardDeadline)) {
            if (request != null && request.finalAnswers() != null && !request.finalAnswers().isEmpty()) {
                Map<UUID, Question> testQuestionsById = new HashMap<>();
                for (TestQuestion tq : testQuestionRepository.findByTestIdOrderByDisplayOrderAsc(test.getId())) {
                    testQuestionsById.put(tq.getQuestion().getId(), tq.getQuestion());
                }
                for (SaveAnswerRequest item : request.finalAnswers()) {
                    Question question = testQuestionsById.get(item.questionId());
                    if (question == null) {
                        throw new ResourceNotFoundException(
                            "QUESTION_NOT_FOUND",
                            "Question Not Found",
                            "Question does not belong to this assessment: " + item.questionId()
                        );
                    }
                    validateSelectedOption(question, item.selectedOptionIndex());
                    upsertAnswer(attempt, question, item.selectedOptionIndex(), now);
                }
            }
            boolean withinGrace = now.isAfter(attempt.getExpiresAt());
            TestAttempt finalized = scoringHelper.finalizeAndScore(
                attempt,
                AttemptStatus.SUBMITTED,
                now,
                withinGrace,
                null
            );
            return AttemptResultResponse.from(finalized);
        }

        TestAttempt timedOut = scoringHelper.finalizeAndScore(
            attempt,
            AttemptStatus.TIMED_OUT,
            now,
            false,
            "Submitted after exam grace window"
        );
        return AttemptResultResponse.from(timedOut);
    }

    @Transactional(readOnly = true)
    public AttemptResultResponse getResult(UUID attemptId, AptitudeUserPrincipal student) {
        TestAttempt attempt = testAttemptRepository.findByIdWithTest(attemptId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "ATTEMPT_NOT_FOUND",
                "Attempt Not Found",
                "Attempt not found: " + attemptId
            ));
        enforceOwnership(attempt, student);

        if (attempt.getStatus() == AttemptStatus.IN_PROGRESS) {
            throw new ConflictException(
                "ATTEMPT_NOT_FINALIZED",
                "Attempt Not Finalized",
                "Results are available only after submitting the assessment."
            );
        }
        return AttemptResultResponse.from(attempt);
    }

    @Transactional(readOnly = true)
    public List<StudentAttemptSummaryResponse> listMyAttempts(AptitudeUserPrincipal student) {
        return testAttemptRepository.findByStudentIdOrderByStartedAtDesc(student.getId())
            .stream()
            .map(StudentAttemptSummaryResponse::from)
            .toList();
    }

    private AttemptSessionResponse buildSessionResponse(TestAttempt attempt, Instant now) {
        TestAssessment test = attempt.getTest();
        List<TestQuestion> attached = new ArrayList<>(
            testQuestionRepository.findByTestIdOrderByDisplayOrderAsc(test.getId())
        );

        if (test.isShuffleQuestions()) {
            long seed = attempt.getId().getMostSignificantBits() ^ attempt.getId().getLeastSignificantBits();
            Collections.shuffle(attached, new Random(seed));
        }

        List<StudentQuestionDto> questions = new ArrayList<>(attached.size());
        for (int i = 0; i < attached.size(); i++) {
            questions.add(StudentQuestionDto.from(attached.get(i), i));
        }

        List<SavedAnswerDto> savedAnswers = attemptAnswerRepository.findByAttemptId(attempt.getId())
            .stream()
            .map(ans -> new SavedAnswerDto(
                ans.getQuestion().getId(),
                ans.getSelectedOptionIndex(),
                ans.getAnsweredAt()
            ))
            .toList();

        long remainingSeconds = Math.max(0L, Duration.between(now, attempt.getExpiresAt()).getSeconds());

        return new AttemptSessionResponse(
            attempt.getId(),
            test.getId(),
            test.getTitle(),
            attempt.getStatus(),
            attempt.getStartedAt(),
            attempt.getExpiresAt(),
            test.getGraceWindowSeconds(),
            remainingSeconds,
            attempt.getStrikeCount(),
            test.getMaxStrikes(),
            test.isProctoringRequired(),
            questions,
            savedAnswers
        );
    }

    private boolean isStudentEligible(TestAssessment test, AptitudeUserPrincipal student) {
        if (test.getAssignmentMode() == AssignmentMode.ASSIGNED_ONLY) {
            return testAssignmentRepository.existsByTestIdAndStudentEmailIgnoreCase(test.getId(), student.getEmail());
        }
        boolean departmentMatch = "ALL".equalsIgnoreCase(test.getDepartment())
            || test.getDepartment().equalsIgnoreCase(student.getDepartment());
        boolean passingYearMatch = test.getTargetPassingYear() == null
            || Objects.equals(test.getTargetPassingYear(), student.getPassingYear());
        return departmentMatch && passingYearMatch;
    }

    private static void validateTestActiveWindow(TestAssessment test, Instant now) {
        if (test.getStatus() != TestStatus.PUBLISHED) {
            throw new BusinessRuleException(
                "TEST_NOT_ACTIVE",
                "Test Not Active",
                "This assessment is not currently open for attempts."
            );
        }
        if (test.getStartsAt() != null && now.isBefore(test.getStartsAt())) {
            throw new BusinessRuleException(
                "TEST_NOT_ACTIVE",
                "Test Not Active",
                "This assessment window has not started yet."
            );
        }
        if (test.getEndsAt() != null && now.isAfter(test.getEndsAt())) {
            throw new BusinessRuleException(
                "TEST_NOT_ACTIVE",
                "Test Not Active",
                "This assessment window has already closed."
            );
        }
    }

    private static BigDecimal computeTotalMarks(List<TestQuestion> questions) {
        BigDecimal total = BigDecimal.ZERO;
        for (TestQuestion tq : questions) {
            int marks = tq.getMarksOverride() != null ? tq.getMarksOverride() : tq.getQuestion().getMarks();
            total = total.add(BigDecimal.valueOf(marks));
        }
        return total;
    }

    private TestAssessment findTestOrThrow(UUID testId) {
        return testRepository.findById(testId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "TEST_NOT_FOUND",
                "Test Not Found",
                "Assessment not found: " + testId
            ));
    }

    private TestQuestion findTestQuestionOrThrow(UUID testId, UUID questionId) {
        return testQuestionRepository.findByTestIdOrderByDisplayOrderAsc(testId).stream()
            .filter(tq -> tq.getQuestion().getId().equals(questionId))
            .findFirst()
            .orElseThrow(() -> new ResourceNotFoundException(
                "QUESTION_NOT_FOUND",
                "Question Not Found",
                "Question does not belong to this assessment: " + questionId
            ));
    }

    private static void validateSelectedOption(Question question, Integer selectedOptionIndex) {
        if (selectedOptionIndex == null) {
            return;
        }
        if (selectedOptionIndex < 0 || selectedOptionIndex >= question.getOptions().size()) {
            throw new BusinessRuleException(
                "INVALID_OPTION_INDEX",
                "Invalid Option Index",
                "Selected option index is out of range for question: " + question.getId()
            );
        }
    }

    private AttemptAnswer upsertAnswer(
        TestAttempt attempt,
        Question question,
        Integer selectedOptionIndex,
        Instant now
    ) {
        AttemptAnswer answer = attemptAnswerRepository
            .findByAttemptIdAndQuestionId(attempt.getId(), question.getId())
            .orElseGet(() -> {
                AttemptAnswer created = new AttemptAnswer();
                created.setAttempt(attempt);
                created.setQuestion(question);
                return created;
            });
        answer.setSelectedOptionIndex(selectedOptionIndex);
        answer.setAnsweredAt(now);
        return attemptAnswerRepository.save(answer);
    }

    private static void enforceOwnership(TestAttempt attempt, AptitudeUserPrincipal student) {
        if (!attempt.getStudentId().equals(student.getId())) {
            throw new ForbiddenOperationException(
                "ACCESS_DENIED",
                "You do not have permission to access this assessment attempt."
            );
        }
    }
}
