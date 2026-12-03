package com.kpr.pip.compiler.dto.request;

import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record InternalExecuteRequest(
    @NotNull(message = "Language is required")
    ProgrammingLanguage language,

    @NotBlank(message = "Source code is required")
    @Size(max = 65536, message = "Source code must not exceed 65536 characters")
    String sourceCode,

    @NotEmpty(message = "At least one test case is required")
    @Size(max = 20, message = "At most 20 test cases are allowed")
    List<@Valid InternalTestCaseRequest> testCases,

    @Min(value = 500, message = "timeoutMs must be at least 500")
    @Max(value = 5000, message = "timeoutMs must not exceed 5000")
    Integer timeoutMs
) {
}
