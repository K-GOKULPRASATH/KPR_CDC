package com.kpr.pip.aptitude.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record QuestionOptionRequest(
    @Min(value = 0, message = "Option index must be zero or positive")
    int index,

    @NotBlank(message = "Option text is required")
    @Size(max = 500, message = "Option text must not exceed 500 characters")
    String text
) {
    public QuestionOptionRequest {
        text = text != null ? text.trim() : null;
    }
}
