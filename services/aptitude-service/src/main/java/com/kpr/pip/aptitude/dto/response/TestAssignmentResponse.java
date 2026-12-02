package com.kpr.pip.aptitude.dto.response;

import java.util.UUID;

public record TestAssignmentResponse(
    UUID testId,
    int addedCount,
    long totalAssigned
) {
}
