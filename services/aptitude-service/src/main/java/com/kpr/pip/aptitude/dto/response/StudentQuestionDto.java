package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.Difficulty;
import com.kpr.pip.aptitude.entity.Question;
import com.kpr.pip.aptitude.entity.QuestionCategory;
import com.kpr.pip.aptitude.entity.QuestionOption;
import com.kpr.pip.aptitude.entity.TestQuestion;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Candidate-safe question DTO omitting {@code correctOptionIndex} and {@code explanation}.
 */
public record StudentQuestionDto(
    UUID questionId,
    int displayOrder,
    String title,
    String prompt,
    QuestionCategory category,
    Difficulty difficulty,
    List<QuestionOption> options,
    int marks,
    BigDecimal negativeMarks
) {
    public static StudentQuestionDto from(TestQuestion tq, int displayOrder) {
        Question q = tq.getQuestion();
        int effectiveMarks = tq.getMarksOverride() != null ? tq.getMarksOverride() : q.getMarks();
        return new StudentQuestionDto(
            q.getId(),
            displayOrder,
            q.getTitle(),
            q.getPrompt(),
            q.getCategory(),
            q.getDifficulty(),
            q.getOptions(),
            effectiveMarks,
            q.getNegativeMarks()
        );
    }
}
