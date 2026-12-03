package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.CodingProblem;
import com.kpr.pip.compiler.entity.ProblemDifficulty;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Student-facing problem detail view containing statement, starter templates, and sample test cases only.
 */
public record StudentCodingProblemDetailResponse(
    UUID id,
    String slug,
    String title,
    String statement,
    ProblemDifficulty difficulty,
    String department,
    Integer targetPassingYear,
    List<ProgrammingLanguage> allowedLanguages,
    Map<ProgrammingLanguage, String> starterCode,
    Integer timeLimitMs,
    Integer memoryLimitMb,
    List<StudentSampleTestCaseDto> sampleTestCases,
    Instant updatedAt
) {
    /**
     * Maps a {@link CodingProblem} and pre-filtered sample cases to a student-safe detail payload.
     */
    public static StudentCodingProblemDetailResponse from(
        CodingProblem problem,
        List<StudentSampleTestCaseDto> sampleTestCases
    ) {
        return new StudentCodingProblemDetailResponse(
            problem.getId(),
            problem.getSlug(),
            problem.getTitle(),
            problem.getStatement(),
            problem.getDifficulty(),
            problem.getDepartment(),
            problem.getTargetPassingYear(),
            problem.getAllowedLanguages() != null ? List.copyOf(problem.getAllowedLanguages()) : List.of(),
            problem.getStarterCode() != null ? Map.copyOf(problem.getStarterCode()) : Map.of(),
            problem.getTimeLimitMs(),
            problem.getMemoryLimitMb(),
            sampleTestCases != null ? List.copyOf(sampleTestCases) : List.of(),
            problem.getUpdatedAt()
        );
    }
}
