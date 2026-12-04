package com.kpr.pip.analytics.dto.response;

import com.kpr.pip.analytics.entity.AuditAction;
import com.kpr.pip.analytics.entity.AuditResourceType;
import com.kpr.pip.analytics.entity.Designation;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AnalyticsAuditLogResponse(
    UUID id,
    UUID actorId,
    String actorEmail,
    Designation actorDesignation,
    AuditAction action,
    AuditResourceType resourceType,
    String resourceId,
    Map<String, Object> metadata,
    Instant occurredAt
) {
}
