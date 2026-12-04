package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.Designation;
import com.kpr.pip.compiler.entity.ProblemDifficulty;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import com.kpr.pip.compiler.entity.SubmissionVerdict;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Compact coding submission summary exposed strictly over {@code /api/v1/compiler/internal/**}.
 * Omits source code, compiler diagnostics, and test-case IO payloads.
 */
public record InternalSubmissionSummaryResponse(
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
