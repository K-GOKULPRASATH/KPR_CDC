package com.kpr.pip.aptitude.dto.response;

import java.time.Instant;
import java.util.UUID;

public record SaveAnswerResponse(
    UUID attemptId,
    UUID questionId,
    Integer selectedOptionIndex,
    Instant answeredAt,
    long remainingSeconds
) {
}
