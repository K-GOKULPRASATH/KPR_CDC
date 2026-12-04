package com.kpr.pip.analytics.dto.internal;

import com.kpr.pip.analytics.entity.Designation;
import com.kpr.pip.analytics.entity.ProblemDifficulty;
import com.kpr.pip.analytics.entity.ProgrammingLanguage;
import com.kpr.pip.analytics.entity.SubmissionVerdict;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record UpstreamSubmissionSummaryDto(
    UUID submissionId,
    UUID problemId,
    String problemSlug,
    String problemTitle,
    ProblemDifficulty difficulty,
    UUID studentId,
    String studentEmail,
    String studentDepartment,
    Integer studentPassingYear,
    Designation studentDesignation,
    ProgrammingLanguage language,
    SubmissionVerdict verdict,
    int passedCases,
    int totalCases,
    BigDecimal scorePercentage,
    long executionTimeMs,
    Instant submittedAt
) {
}
