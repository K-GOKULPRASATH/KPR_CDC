package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.CodingSubmission;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import com.kpr.pip.compiler.entity.SubmissionVerdict;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Student-facing detailed submission view with masked hidden case payloads.
 */
public record StudentSubmissionDetailResponse(
    UUID id,
    UUID problemId,
    String problemSlug,
    String problemTitle,
    ProgrammingLanguage language,
    String sourceCode,
    SubmissionVerdict verdict,
    Integer passedCases,
    Integer totalCases,
    BigDecimal scorePercentage,
    Long executionTimeMs,
    String compilerStderr,
    Instant submittedAt,
    List<StudentSubmissionCaseResultDto> caseResults
) {
    /**
     * Maps a {@link CodingSubmission} and pre-ordered case results to a student-safe detail DTO.
     */
    public static StudentSubmissionDetailResponse from(
        CodingSubmission submission,
        List<StudentSubmissionCaseResultDto> caseResults
    ) {
        return new StudentSubmissionDetailResponse(
            submission.getId(),
            submission.getProblem().getId(),
            submission.getProblem().getSlug(),
            submission.getProblem().getTitle(),
            submission.getLanguage(),
            submission.getSourceCode(),
            submission.getVerdict(),
            submission.getPassedCases(),
            submission.getTotalCases(),
            submission.getScorePercentage(),
            submission.getExecutionTimeMs(),
            submission.getCompilerStderr(),
            submission.getSubmittedAt(),
            caseResults != null ? List.copyOf(caseResults) : List.of()
        );
    }
}
