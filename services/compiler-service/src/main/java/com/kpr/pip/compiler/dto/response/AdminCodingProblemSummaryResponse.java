package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.CodingProblem;
import com.kpr.pip.compiler.entity.ProblemDifficulty;
import com.kpr.pip.compiler.entity.ProblemStatus;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminCodingProblemSummaryResponse(
    UUID id,
    String slug,
    String title,
    ProblemDifficulty difficulty,
    String department,
    Integer targetPassingYear,
    List<ProgrammingLanguage> allowedLanguages,
    ProblemStatus status,
    boolean active,
    long sampleCaseCount,
    long hiddenCaseCount,
    long submissionCount,
    long acceptedCount,
    Instant createdAt,
    Instant updatedAt
) {
    public static AdminCodingProblemSummaryResponse from(
        CodingProblem problem,
        long sampleCaseCount,
        long hiddenCaseCount,
        long submissionCount,
        long acceptedCount
    ) {
        return new AdminCodingProblemSummaryResponse(
            problem.getId(),
            problem.getSlug(),
            problem.getTitle(),
            problem.getDifficulty(),
            problem.getDepartment(),
            problem.getTargetPassingYear(),
            problem.getAllowedLanguages(),
            problem.getStatus(),
            problem.isActive(),
            sampleCaseCount,
            hiddenCaseCount,
            submissionCount,
            acceptedCount,
            problem.getCreatedAt(),
            problem.getUpdatedAt()
        );
    }
}
