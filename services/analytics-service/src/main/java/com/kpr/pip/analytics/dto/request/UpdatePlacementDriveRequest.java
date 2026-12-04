package com.kpr.pip.analytics.dto.request;

import com.kpr.pip.analytics.entity.DriveStatus;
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
import java.util.UUID;

public record UpdatePlacementDriveRequest(
    @NotBlank(message = "Company name is required.")
    @Size(max = 150, message = "Company name must not exceed 150 characters.")
    String companyName,

    @NotBlank(message = "Role title is required.")
    @Size(max = 150, message = "Role title must not exceed 150 characters.")
    String roleTitle,

    @Size(max = 4000, message = "Description must not exceed 4000 characters.")
    String description,

    Instant driveDate,

    @NotEmpty(message = "At least one eligible department (or ALL) is required.")
    List<@NotBlank String> eligibleDepartments,

    @NotNull(message = "Target passing year is required.")
    @Min(value = 2000, message = "Target passing year must be >= 2000.")
    @Max(value = 2100, message = "Target passing year must be <= 2100.")
    Integer targetPassingYear,

    @NotNull(message = "Minimum readiness score is required.")
    @DecimalMin(value = "0.00", message = "Minimum readiness score must be >= 0.")
    @DecimalMax(value = "100.00", message = "Minimum readiness score must be <= 100.")
    BigDecimal minReadinessScore,

    @NotNull(message = "Minimum aptitude percentage is required.")
    @DecimalMin(value = "0.00", message = "Minimum aptitude percentage must be >= 0.")
    @DecimalMax(value = "100.00", message = "Minimum aptitude percentage must be <= 100.")
    BigDecimal minAptitudePercentage,

    @Min(value = 0, message = "Minimum coding solved count must be >= 0.")
    int minCodingSolved,

    @Min(value = 0, message = "Max proctoring strikes must be >= 0.")
    int maxProctoringStrikes,

    boolean excludeEliminated,

    UUID cohortId,

    @NotNull(message = "Drive status is required.")
    DriveStatus status
) {
}
