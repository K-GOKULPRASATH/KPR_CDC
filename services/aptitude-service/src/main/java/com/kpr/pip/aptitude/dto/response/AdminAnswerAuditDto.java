package com.kpr.pip.aptitude.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record AdminAnswerAuditDto(
    UUID questionId,
    String questionTitle,
    Integer selectedOptionIndex,
    Integer correctOptionIndex,
    Boolean isCorrect,
    BigDecimal marksAwarded
) {
}
