package com.kpr.pip.analytics.dto.request;

import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record UpdateCohortMembersRequest(
    @Size(max = 500, message = "Cannot add more than 500 students in one request.")
    List<UUID> addStudentIds,

    @Size(max = 500, message = "Cannot remove more than 500 students in one request.")
    List<UUID> removeStudentIds,

    @Size(max = 300, message = "Notes must not exceed 300 characters.")
    String notes
) {
}
