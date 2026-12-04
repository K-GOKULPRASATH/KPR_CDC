package com.kpr.pip.analytics.dto.response;

import com.kpr.pip.analytics.entity.ProblemDifficulty;
import com.kpr.pip.analytics.entity.ProgrammingLanguage;
import com.kpr.pip.analytics.entity.SubmissionVerdict;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StudentCodingSubmissionItem(
    UUID submissionId,
    UUID problemId,
    String problemSlug,
    String problemTitle,
    ProblemDifficulty difficulty,
    ProgrammingLanguage language,
    SubmissionVerdict verdict,
    int passedCases,
    int totalCases,
    BigDecimal scorePercentage,
    long executionTimeMs,
    Instant submittedAt
) {
}
