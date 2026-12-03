package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.CodingTestCase;
import java.time.Instant;
import java.util.UUID;

public record AdminTestCaseResponse(
    UUID id,
    int displayOrder,
    String stdinInput,
    String expectedOutput,
    boolean isSample,
    String explanation,
    int weight,
    Instant createdAt,
    Instant updatedAt
) {
    public static AdminTestCaseResponse from(CodingTestCase testCase) {
        return new AdminTestCaseResponse(
            testCase.getId(),
            testCase.getDisplayOrder(),
            testCase.getStdinInput(),
            testCase.getExpectedOutput(),
            testCase.isSample(),
            testCase.getExplanation(),
            testCase.getWeight(),
            testCase.getCreatedAt(),
            testCase.getUpdatedAt()
        );
    }
}
