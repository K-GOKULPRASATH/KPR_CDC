package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.CodingProblem;
import com.kpr.pip.compiler.entity.ProblemDifficulty;
import com.kpr.pip.compiler.entity.ProblemStatus;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record AdminCodingProblemDetailResponse(
    UUID id,
    String slug,
    String title,
    String statement,
    ProblemDifficulty difficulty,
    String department,
    Integer targetPassingYear,
    List<ProgrammingLanguage> allowedLanguages,
    Map<ProgrammingLanguage, String> starterCode,
    int timeLimitMs,
    int memoryLimitMb,
    ProblemStatus status,
    boolean active,
    List<AdminTestCaseResponse> testCases,
    UUID createdBy,
    Instant createdAt,
    Instant updatedAt
) {
    public static AdminCodingProblemDetailResponse from(
        CodingProblem problem,
        List<AdminTestCaseResponse> testCases
    ) {
        return new AdminCodingProblemDetailResponse(
            problem.getId(),
            problem.getSlug(),
            problem.getTitle(),
            problem.getStatement(),
            problem.getDifficulty(),
            problem.getDepartment(),
            problem.getTargetPassingYear(),
            problem.getAllowedLanguages(),
            problem.getStarterCode(),
            problem.getTimeLimitMs(),
            problem.getMemoryLimitMb(),
            problem.getStatus(),
            problem.isActive(),
            testCases,
            problem.getCreatedBy(),
            problem.getCreatedAt(),
            problem.getUpdatedAt()
        );
    }
}
