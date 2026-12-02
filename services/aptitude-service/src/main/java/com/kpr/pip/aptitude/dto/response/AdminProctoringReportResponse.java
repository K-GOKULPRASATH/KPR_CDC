package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.AttemptStatus;
import com.kpr.pip.aptitude.entity.Designation;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record AdminProctoringReportResponse(
    UUID attemptId,
    UUID testId,
    String testTitle,
    UUID studentId,
    String studentEmail,
    String studentDepartment,
    Integer studentPassingYear,
    Designation studentDesignation,
    AttemptStatus status,
    int strikeCount,
    int maxStrikes,
    BigDecimal rawScore,
    BigDecimal maxScore,
    BigDecimal percentage,
    boolean passed,
    int correctCount,
    int wrongCount,
    int unansweredCount,
    Instant startedAt,
    Instant expiresAt,
    Instant submittedAt,
    Map<String, Object> proctoringSummary,
    List<AdminAnswerAuditDto> answers,
    List<ProctoringEventDto> events
) {
}
