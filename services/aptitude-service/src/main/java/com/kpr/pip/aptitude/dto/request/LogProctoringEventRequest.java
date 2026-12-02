package com.kpr.pip.aptitude.dto.request;

import com.kpr.pip.aptitude.entity.ProctoringEventType;
import com.kpr.pip.aptitude.entity.ProctoringSeverity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record LogProctoringEventRequest(
    @NotNull(message = "Client event ID is required")
    UUID clientEventId,

    @NotNull(message = "Event type is required")
    ProctoringEventType eventType,

    @NotNull(message = "Severity is required")
    ProctoringSeverity severity,

    @NotBlank(message = "Detail is required")
    @Size(max = 500, message = "Detail must not exceed 500 characters")
    String detail,

    Instant clientTimestamp,

    Map<String, Object> metadata
) {
    public LogProctoringEventRequest {
        detail = detail != null ? detail.trim() : null;
    }
}
