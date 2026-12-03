package com.kpr.pip.compiler.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InternalTestCaseRequest(
    @NotNull(message = "input is required")
    @Size(max = 65536, message = "input must not exceed 65536 characters")
    String input,

    @NotNull(message = "expectedOutput is required")
    @Size(max = 65536, message = "expectedOutput must not exceed 65536 characters")
    String expectedOutput
) {
}
