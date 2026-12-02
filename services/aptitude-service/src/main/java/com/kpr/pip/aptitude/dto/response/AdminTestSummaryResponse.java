package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.AssignmentMode;
import com.kpr.pip.aptitude.entity.TestAssessment;
import com.kpr.pip.aptitude.entity.TestStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AdminTestSummaryResponse(
    UUID id,
    String title,
    String description,
    String department,
    Integer targetPassingYear,
    AssignmentMode assignmentMode,
    Integer durationMinutes,
    Integer maxStrikes,
    BigDecimal passPercentage,
    boolean proctoringRequired,
    TestStatus status,
    Instant startsAt,
    Instant endsAt,
    int questionCount,
    long assignedCount,
    Instant createdAt,
    Instant updatedAt
) {
    public static AdminTestSummaryResponse from(TestAssessment test, int questionCount, long assignedCount) {
        return new AdminTestSummaryResponse(
            test.getId(),
            test.getTitle(),
            test.getDescription(),
            test.getDepartment(),
            test.getTargetPassingYear(),
            test.getAssignmentMode(),
            test.getDurationMinutes(),
            test.getMaxStrikes(),
            test.getPassPercentage(),
            test.isProctoringRequired(),
            test.getStatus(),
            test.getStartsAt(),
            test.getEndsAt(),
            questionCount,
            assignedCount,
            test.getCreatedAt(),
            test.getUpdatedAt()
        );
    }
}
