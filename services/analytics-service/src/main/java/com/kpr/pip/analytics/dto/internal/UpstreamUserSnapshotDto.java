package com.kpr.pip.analytics.dto.internal;

import com.kpr.pip.analytics.entity.Designation;
import com.kpr.pip.analytics.entity.Role;
import java.time.Instant;
import java.util.UUID;

public record UpstreamUserSnapshotDto(
    UUID id,
    String name,
    String email,
    Role role,
    Designation designation,
    String department,
    Integer passingYear,
    boolean active,
    Instant createdAt,
    Instant updatedAt
) {
}
