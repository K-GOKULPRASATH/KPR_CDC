package com.kpr.pip.compiler.dto.response;

import com.kpr.pip.compiler.entity.CodingTestCase;
import java.util.UUID;

/**
 * Sample test case DTO exposed to students (never mapped for hidden test cases).
 */
public record StudentSampleTestCaseDto(
    UUID id,
    Integer displayOrder,
    String stdinInput,
    String expectedOutput,
    String explanation
) {
    /**
     * Maps a sample {@link CodingTestCase} entity to a student-safe DTO.
     */
    public static StudentSampleTestCaseDto from(CodingTestCase testCase) {
        if (!testCase.isSample()) {
            throw new IllegalArgumentException("Hidden test cases cannot be mapped to StudentSampleTestCaseDto");
        }
        return new StudentSampleTestCaseDto(
            testCase.getId(),
            testCase.getDisplayOrder(),
            testCase.getStdinInput(),
            testCase.getExpectedOutput(),
            testCase.getExplanation()
        );
    }
}
