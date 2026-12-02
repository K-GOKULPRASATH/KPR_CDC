package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.AssignmentMode;
import com.kpr.pip.aptitude.entity.TestAssessment;
import com.kpr.pip.aptitude.entity.TestStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminTestDetailResponse(
    UUID id,
    String title,
    String description,
    String department,
    Integer targetPassingYear,
    AssignmentMode assignmentMode,
    Integer durationMinutes,
    Integer graceWindowSeconds,
    Integer maxStrikes,
    BigDecimal passPercentage,
    boolean shuffleQuestions,
    boolean proctoringRequired,
    TestStatus status,
    Instant startsAt,
    Instant endsAt,
    long assignedCount,
    List<AdminTestQuestionResponse> questions,
    UUID createdBy,
    Instant createdAt,
    Instant updatedAt
) {
    public static AdminTestDetailResponse from(
        TestAssessment test,
        long assignedCount,
        List<AdminTestQuestionResponse> questions
    ) {
        return new AdminTestDetailResponse(
            test.getId(),
            test.getTitle(),
            test.getDescription(),
            test.getDepartment(),
            test.getTargetPassingYear(),
            test.getAssignmentMode(),
            test.getDurationMinutes(),
            test.getGraceWindowSeconds(),
            test.getMaxStrikes(),
            test.getPassPercentage(),
            test.isShuffleQuestions(),
            test.isProctoringRequired(),
            test.getStatus(),
            test.getStartsAt(),
            test.getEndsAt(),
            assignedCount,
            questions,
            test.getCreatedBy(),
            test.getCreatedAt(),
            test.getUpdatedAt()
        );
    }
}
