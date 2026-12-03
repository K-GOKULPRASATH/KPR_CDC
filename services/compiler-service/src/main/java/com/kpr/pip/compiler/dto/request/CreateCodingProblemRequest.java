package com.kpr.pip.compiler.dto.request;

import com.kpr.pip.compiler.entity.ProblemDifficulty;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

public record CreateCodingProblemRequest(
    @NotBlank(message = "Title is required")
    @Size(min = 3, max = 200, message = "Title must be between 3 and 200 characters")
    String title,

    @Size(max = 120, message = "Slug must not exceed 120 characters")
    @Pattern(regexp = "^[a-z0-9-]*$", message = "Slug may contain only lowercase letters, digits, and hyphens")
    String slug,

    @NotBlank(message = "Statement is required")
    @Size(max = 32768, message = "Statement must not exceed 32768 characters")
    String statement,

    @NotNull(message = "Difficulty is required")
    ProblemDifficulty difficulty,

    @NotBlank(message = "Department is required")
    @Size(max = 100, message = "Department must not exceed 100 characters")
    String department,

    @Min(value = 2000, message = "Passing year must be >= 2000")
    @Max(value = 2100, message = "Passing year must be <= 2100")
    Integer targetPassingYear,

    @NotEmpty(message = "At least one allowed language is required")
    @Size(max = 4, message = "At most 4 languages may be specified")
    List<@NotNull ProgrammingLanguage> allowedLanguages,

    Map<ProgrammingLanguage, @Size(max = 16384, message = "Starter code must not exceed 16384 characters") String> starterCode,

    @Min(value = 500, message = "Time limit must be at least 500 ms")
    @Max(value = 5000, message = "Time limit must not exceed 5000 ms")
    Integer timeLimitMs,

    @Min(value = 64, message = "Memory limit must be at least 64 MB")
    @Max(value = 512, message = "Memory limit must not exceed 512 MB")
    Integer memoryLimitMb,

    @NotEmpty(message = "At least one test case is required")
    @Size(max = 20, message = "At most 20 test cases are allowed per problem")
    List<@Valid UpsertTestCaseRequest> testCases
) {
    public CreateCodingProblemRequest {
        title = title != null ? title.trim() : null;
        slug = slug != null ? slug.trim().toLowerCase() : null;
        statement = statement != null ? statement.trim() : null;
        department = department != null ? department.trim() : null;
    }
}
