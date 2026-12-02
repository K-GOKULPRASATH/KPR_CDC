package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.AttemptStatus;
import java.util.UUID;

public record ProctoringEventResponse(
    UUID eventId,
    int strikeCount,
    int maxStrikes,
    AttemptStatus attemptStatus,
    boolean eliminated
) {
}
