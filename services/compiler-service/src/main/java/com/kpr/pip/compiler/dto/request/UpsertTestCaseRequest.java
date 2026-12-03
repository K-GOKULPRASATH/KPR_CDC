package com.kpr.pip.compiler.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpsertTestCaseRequest(
    @NotNull(message = "Display order is required")
    @Min(value = 0, message = "Display order must be zero or positive")
    Integer displayOrder,

    @NotNull(message = "stdinInput is required")
    @Size(max = 65536, message = "stdinInput must not exceed 65536 characters")
    String stdinInput,

    @NotNull(message = "expectedOutput is required")
    @Size(max = 65536, message = "expectedOutput must not exceed 65536 characters")
    String expectedOutput,

    boolean isSample,

    @Size(max = 500, message = "Explanation must not exceed 500 characters")
    String explanation,

    @Min(value = 1, message = "Weight must be at least 1")
    Integer weight
) {
    public UpsertTestCaseRequest {
        explanation = explanation != null ? explanation.trim() : null;
    }
}
