package com.kpr.pip.analytics.dto.request;

import com.kpr.pip.analytics.entity.CohortType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;

public record CreateCohortRequest(
    @NotBlank(message = "Cohort name is required.")
    @Size(max = 150, message = "Cohort name must not exceed 150 characters.")
    String name,

    @Size(max = 500, message = "Description must not exceed 500 characters.")
    String description,

    @NotNull(message = "Cohort type is required.")
    CohortType cohortType,

    @NotBlank(message = "Department is required.")
    @Size(max = 100, message = "Department must not exceed 100 characters.")
    String department,

    @Min(value = 2000, message = "Target passing year must be >= 2000.")
    @Max(value = 2100, message = "Target passing year must be <= 2100.")
    Integer targetPassingYear,

    Map<String, Object> filterCriteria
) {
}
