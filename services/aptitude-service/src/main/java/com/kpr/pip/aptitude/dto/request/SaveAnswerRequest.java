package com.kpr.pip.aptitude.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record SaveAnswerRequest(
    @NotNull(message = "Question ID is required")
    UUID questionId,

    @Min(value = 0, message = "Selected option index must be zero or positive")
    Integer selectedOptionIndex
) {
}
