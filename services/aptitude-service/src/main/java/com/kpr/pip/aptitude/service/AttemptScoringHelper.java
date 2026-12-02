package com.kpr.pip.aptitude.service;

import com.kpr.pip.aptitude.entity.AttemptAnswer;
import com.kpr.pip.aptitude.entity.AttemptStatus;
import com.kpr.pip.aptitude.entity.Question;
import com.kpr.pip.aptitude.entity.TestAssessment;
import com.kpr.pip.aptitude.entity.TestAttempt;
import com.kpr.pip.aptitude.entity.TestQuestion;
import com.kpr.pip.aptitude.repository.AttemptAnswerRepository;
import com.kpr.pip.aptitude.repository.TestAttemptRepository;
import com.kpr.pip.aptitude.repository.TestQuestionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Shared transactional MCQ grading helper invoked on submission, timeout, and proctoring elimination.
 */
@Component
public class AttemptScoringHelper {

    private final TestQuestionRepository testQuestionRepository;
    private final AttemptAnswerRepository attemptAnswerRepository;
    private final TestAttemptRepository testAttemptRepository;

    public AttemptScoringHelper(
        TestQuestionRepository testQuestionRepository,
        AttemptAnswerRepository attemptAnswerRepository,
        TestAttemptRepository testAttemptRepository
    ) {
        this.testQuestionRepository = testQuestionRepository;
        this.attemptAnswerRepository = attemptAnswerRepository;
        this.testAttemptRepository = testAttemptRepository;
    }

    public TestAttempt finalizeAndScore(
        TestAttempt attempt,
        AttemptStatus finalStatus,
        Instant submittedAt,
        boolean submittedWithinGrace,
        String terminatedReason
    ) {
        TestAssessment test = attempt.getTest();
        List<TestQuestion> testQuestions = testQuestionRepository.findByTestIdOrderByDisplayOrderAsc(test.getId());
        List<AttemptAnswer> existingAnswers = attemptAnswerRepository.findByAttemptId(attempt.getId());

        Map<UUID, AttemptAnswer> answersByQuestionId = new HashMap<>();
        for (AttemptAnswer answer : existingAnswers) {
            answersByQuestionId.put(answer.getQuestion().getId(), answer);
        }

        BigDecimal rawScore = BigDecimal.ZERO;
        BigDecimal maxScore = BigDecimal.ZERO;
        int correctCount = 0;
        int wrongCount = 0;
        int unansweredCount = 0;

        for (TestQuestion tq : testQuestions) {
            Question question = tq.getQuestion();
            BigDecimal effectiveMarks = BigDecimal.valueOf(
                tq.getMarksOverride() != null ? tq.getMarksOverride() : question.getMarks()
            );
            maxScore = maxScore.add(effectiveMarks);

            AttemptAnswer answer = answersByQuestionId.get(question.getId());
            Integer selected = answer != null ? answer.getSelectedOptionIndex() : null;

            if (selected == null) {
                unansweredCount++;
                if (answer != null) {
                    answer.setIsCorrect(null);
                    answer.setMarksAwarded(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                }
            } else if (selected.equals(question.getCorrectOptionIndex())) {
                correctCount++;
                rawScore = rawScore.add(effectiveMarks);
                answer.setIsCorrect(true);
                answer.setMarksAwarded(effectiveMarks.setScale(2, RoundingMode.HALF_UP));
            } else {
                wrongCount++;
                BigDecimal penalty = question.getNegativeMarks() != null
                    ? question.getNegativeMarks()
                    : BigDecimal.ZERO;
                rawScore = rawScore.subtract(penalty);
                answer.setIsCorrect(false);
                answer.setMarksAwarded(penalty.negate().setScale(2, RoundingMode.HALF_UP));
            }
        }

        if (!existingAnswers.isEmpty()) {
            attemptAnswerRepository.saveAll(existingAnswers);
        }

        if (rawScore.compareTo(BigDecimal.ZERO) < 0) {
            rawScore = BigDecimal.ZERO;
        }
        rawScore = rawScore.setScale(2, RoundingMode.HALF_UP);
        maxScore = maxScore.setScale(2, RoundingMode.HALF_UP);

        BigDecimal percentage = maxScore.compareTo(BigDecimal.ZERO) > 0
            ? rawScore.multiply(BigDecimal.valueOf(100)).divide(maxScore, 2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        boolean passed = finalStatus != AttemptStatus.ELIMINATED
            && percentage.compareTo(test.getPassPercentage()) >= 0;

        Map<String, Object> summary = new LinkedHashMap<>(attempt.getProctoringSummary());
        summary.put("submittedWithinGrace", submittedWithinGrace);
        if (terminatedReason != null) {
            summary.put("terminatedReason", terminatedReason);
        }

        attempt.setStatus(finalStatus);
        attempt.setSubmittedAt(submittedAt);
        attempt.setRawScore(rawScore);
        attempt.setMaxScore(maxScore);
        attempt.setPercentage(percentage);
        attempt.setPassed(passed);
        attempt.setCorrectCount(correctCount);
        attempt.setWrongCount(wrongCount);
        attempt.setUnansweredCount(unansweredCount);
        attempt.setProctoringSummary(summary);

        return testAttemptRepository.save(attempt);
    }
}
