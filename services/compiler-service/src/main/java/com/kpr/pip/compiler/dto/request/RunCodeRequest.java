package com.kpr.pip.compiler.dto.request;

import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RunCodeRequest(
    @NotNull(message = "Language is required")
    ProgrammingLanguage language,

    @NotBlank(message = "Source code is required")
    @Size(max = 65536, message = "Source code must not exceed 65536 characters")
    String sourceCode,

    @Size(max = 65536, message = "Custom stdin must not exceed 65536 characters")
    String customStdin
) {
}
