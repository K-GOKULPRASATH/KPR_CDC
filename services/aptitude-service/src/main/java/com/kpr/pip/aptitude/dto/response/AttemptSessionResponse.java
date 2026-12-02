package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.AttemptStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AttemptSessionResponse(
    UUID attemptId,
    UUID testId,
    String testTitle,
    AttemptStatus status,
    Instant startedAt,
    Instant expiresAt,
    int graceWindowSeconds,
    long remainingSeconds,
    int strikeCount,
    int maxStrikes,
    boolean proctoringRequired,
    List<StudentQuestionDto> questions,
    List<SavedAnswerDto> savedAnswers
) {
}
