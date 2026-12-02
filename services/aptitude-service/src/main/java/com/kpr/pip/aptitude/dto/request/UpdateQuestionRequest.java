package com.kpr.pip.aptitude.dto.request;

import com.kpr.pip.aptitude.entity.Difficulty;
import com.kpr.pip.aptitude.entity.QuestionCategory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record UpdateQuestionRequest(
    @NotBlank(message = "Title is required")
    @Size(max = 200, message = "Title must not exceed 200 characters")
    String title,

    @NotBlank(message = "Prompt is required")
    String prompt,

    @NotNull(message = "Category is required")
    QuestionCategory category,

    @NotNull(message = "Difficulty is required")
    Difficulty difficulty,

    @NotNull(message = "Options are required")
    @Size(min = 2, max = 6, message = "Questions must have between 2 and 6 options")
    List<@Valid QuestionOptionRequest> options,

    @NotNull(message = "Correct option index is required")
    @Min(value = 0, message = "Correct option index must be zero or positive")
    Integer correctOptionIndex,

    @Size(max = 4000, message = "Explanation must not exceed 4000 characters")
    String explanation,

    @Min(value = 1, message = "Marks must be at least 1")
    Integer marks,

    @DecimalMin(value = "0.00", message = "Negative marks cannot be negative")
    BigDecimal negativeMarks,

    Boolean active
) {
    public UpdateQuestionRequest {
        title = title != null ? title.trim() : null;
        prompt = prompt != null ? prompt.trim() : null;
        explanation = explanation != null ? explanation.trim() : null;
    }
}
