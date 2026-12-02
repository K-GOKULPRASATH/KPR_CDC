package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.ProctoringEvent;
import com.kpr.pip.aptitude.entity.ProctoringEventType;
import com.kpr.pip.aptitude.entity.ProctoringSeverity;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record ProctoringEventDto(
    UUID id,
    UUID clientEventId,
    ProctoringEventType eventType,
    ProctoringSeverity severity,
    Integer strikeNumber,
    String detail,
    Map<String, Object> metadata,
    Instant occurredAt
) {
    public static ProctoringEventDto from(ProctoringEvent event) {
        return new ProctoringEventDto(
            event.getId(),
            event.getClientEventId(),
            event.getEventType(),
            event.getSeverity(),
            event.getStrikeNumber(),
            event.getDetail(),
            event.getMetadata(),
            event.getOccurredAt()
        );
    }
}
