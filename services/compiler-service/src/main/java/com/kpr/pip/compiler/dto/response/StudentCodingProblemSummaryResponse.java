package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.CodingProblem;
import com.kpr.pip.compiler.entity.ProblemDifficulty;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Student-facing catalog summary of an eligible published coding problem.
 */
public record StudentCodingProblemSummaryResponse(
    UUID id,
    String slug,
    String title,
    ProblemDifficulty difficulty,
    String department,
    Integer targetPassingYear,
    List<ProgrammingLanguage> allowedLanguages,
    Integer timeLimitMs,
    Integer memoryLimitMb,
    Instant updatedAt
) {
    /**
     * Maps a published {@link CodingProblem} to its student summary representation.
     */
    public static StudentCodingProblemSummaryResponse from(CodingProblem problem) {
        return new StudentCodingProblemSummaryResponse(
            problem.getId(),
            problem.getSlug(),
            problem.getTitle(),
            problem.getDifficulty(),
            problem.getDepartment(),
            problem.getTargetPassingYear(),
            problem.getAllowedLanguages() != null ? List.copyOf(problem.getAllowedLanguages()) : List.of(),
            problem.getTimeLimitMs(),
            problem.getMemoryLimitMb(),
            problem.getUpdatedAt()
        );
    }
}
