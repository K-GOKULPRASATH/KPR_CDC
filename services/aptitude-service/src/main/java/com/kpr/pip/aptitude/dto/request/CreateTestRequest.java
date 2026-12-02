package com.kpr.pip.aptitude.dto.request;

import com.kpr.pip.aptitude.entity.AssignmentMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CreateTestRequest(
    @NotBlank(message = "Title is required")
    @Size(max = 200, message = "Title must not exceed 200 characters")
    String title,

    @Size(max = 4000, message = "Description must not exceed 4000 characters")
    String description,

    @NotBlank(message = "Department is required")
    @Size(max = 100, message = "Department must not exceed 100 characters")
    String department,

    @Min(value = 2000, message = "Passing year must be >= 2000")
    @Max(value = 2100, message = "Passing year must be <= 2100")
    Integer targetPassingYear,

    @NotNull(message = "Assignment mode is required")
    AssignmentMode assignmentMode,

    @NotNull(message = "Duration is required")
    @Min(value = 1, message = "Duration must be at least 1 minute")
    @Max(value = 240, message = "Duration must not exceed 240 minutes")
    Integer durationMinutes,

    @Min(value = 0, message = "Grace window cannot be negative")
    @Max(value = 300, message = "Grace window must not exceed 300 seconds")
    Integer graceWindowSeconds,

    @Min(value = 1, message = "Max strikes must be at least 1")
    @Max(value = 10, message = "Max strikes must not exceed 10")
    Integer maxStrikes,

    @DecimalMin(value = "0.00", message = "Pass percentage must be >= 0")
    @DecimalMax(value = "100.00", message = "Pass percentage must be <= 100")
    BigDecimal passPercentage,

    boolean shuffleQuestions,

    boolean proctoringRequired,

    Instant startsAt,

    Instant endsAt,

    @NotEmpty(message = "At least one question must be attached to a test")
    List<@Valid TestQuestionItemRequest> questions
) {
    public CreateTestRequest {
        title = title != null ? title.trim() : null;
        description = description != null ? description.trim() : null;
        department = department != null ? department.trim() : null;
    }
}
