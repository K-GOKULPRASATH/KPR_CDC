package com.kpr.pip.aptitude.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TestQuestionItemRequest(
    @NotNull(message = "Question ID is required")
    UUID questionId,

    @NotNull(message = "Display order is required")
    @Min(value = 0, message = "Display order must be zero or positive")
    Integer displayOrder,

    @Min(value = 1, message = "Marks override must be at least 1")
    Integer marksOverride
) {
}
