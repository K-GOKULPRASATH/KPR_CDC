package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.CodingSubmission;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import com.kpr.pip.compiler.entity.SubmissionVerdict;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Student-facing submission summary row for personal submission history.
 */
public record StudentSubmissionSummaryResponse(
    UUID id,
    UUID problemId,
    String problemSlug,
    String problemTitle,
    ProgrammingLanguage language,
    SubmissionVerdict verdict,
    Integer passedCases,
    Integer totalCases,
    BigDecimal scorePercentage,
    Long executionTimeMs,
    Instant submittedAt
) {
    /**
     * Maps a {@link CodingSubmission} entity to a student summary DTO.
     */
    public static StudentSubmissionSummaryResponse from(CodingSubmission submission) {
        return new StudentSubmissionSummaryResponse(
            submission.getId(),
            submission.getProblem().getId(),
            submission.getProblem().getSlug(),
            submission.getProblem().getTitle(),
            submission.getLanguage(),
            submission.getVerdict(),
            submission.getPassedCases(),
            submission.getTotalCases(),
            submission.getScorePercentage(),
            submission.getExecutionTimeMs(),
            submission.getSubmittedAt()
        );
    }
}
