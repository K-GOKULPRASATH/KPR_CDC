package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.AttemptStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StudentTestListItemResponse(
    UUID id,
    String title,
    String description,
    String department,
    Integer targetPassingYear,
    Integer durationMinutes,
    Integer maxStrikes,
    boolean proctoringRequired,
    int questionCount,
    BigDecimal totalMarks,
    Instant startsAt,
    Instant endsAt,
    UUID attemptId,
    AttemptStatus attemptStatus
) {
}
