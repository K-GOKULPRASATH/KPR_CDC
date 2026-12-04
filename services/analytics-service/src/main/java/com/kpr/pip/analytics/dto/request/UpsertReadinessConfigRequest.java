package com.kpr.pip.analytics.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpsertReadinessConfigRequest(
    @NotBlank(message = "Config name is required.")
    @Size(max = 120, message = "Config name must not exceed 120 characters.")
    String name,

    @NotBlank(message = "Department is required (use ALL for institutional default).")
    @Size(max = 100, message = "Department must not exceed 100 characters.")
    String department,

    @Min(value = 2000, message = "Target passing year must be >= 2000.")
    @Max(value = 2100, message = "Target passing year must be <= 2100.")
    Integer targetPassingYear,

    @NotNull(message = "Aptitude weight is required.")
    @DecimalMin(value = "0.00", message = "Aptitude weight must be >= 0.")
    @DecimalMax(value = "100.00", message = "Aptitude weight must be <= 100.")
    BigDecimal aptitudeWeight,

    @NotNull(message = "Coding weight is required.")
    @DecimalMin(value = "0.00", message = "Coding weight must be >= 0.")
    @DecimalMax(value = "100.00", message = "Coding weight must be <= 100.")
    BigDecimal codingWeight,

    @NotNull(message = "Consistency weight is required.")
    @DecimalMin(value = "0.00", message = "Consistency weight must be >= 0.")
    @DecimalMax(value = "100.00", message = "Consistency weight must be <= 100.")
    BigDecimal consistencyWeight,

    @Min(value = 0, message = "Minimum aptitude tests benchmark must be >= 0.")
    int minAptitudeTests,

    @Min(value = 0, message = "Minimum coding solved benchmark must be >= 0.")
    int minCodingSolved,

    @NotNull(message = "Ready threshold score is required.")
    @DecimalMin(value = "0.00", message = "Ready threshold must be >= 0.")
    @DecimalMax(value = "100.00", message = "Ready threshold must be <= 100.")
    BigDecimal readyThresholdScore,

    @NotNull(message = "Developing threshold score is required.")
    @DecimalMin(value = "0.00", message = "Developing threshold must be >= 0.")
    @DecimalMax(value = "100.00", message = "Developing threshold must be <= 100.")
    BigDecimal developingThresholdScore
) {
}
