package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.Difficulty;
import com.kpr.pip.aptitude.entity.Question;
import com.kpr.pip.aptitude.entity.QuestionCategory;
import com.kpr.pip.aptitude.entity.QuestionOption;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminQuestionResponse(
    UUID id,
    String title,
    String prompt,
    QuestionCategory category,
    Difficulty difficulty,
    List<QuestionOption> options,
    Integer correctOptionIndex,
    String explanation,
    Integer marks,
    BigDecimal negativeMarks,
    boolean active,
    UUID createdBy,
    Instant createdAt,
    Instant updatedAt
) {
    public static AdminQuestionResponse from(Question question) {
        return new AdminQuestionResponse(
            question.getId(),
            question.getTitle(),
            question.getPrompt(),
            question.getCategory(),
            question.getDifficulty(),
            question.getOptions(),
            question.getCorrectOptionIndex(),
            question.getExplanation(),
            question.getMarks(),
            question.getNegativeMarks(),
            question.isActive(),
            question.getCreatedBy(),
            question.getCreatedAt(),
            question.getUpdatedAt()
        );
    }
}
