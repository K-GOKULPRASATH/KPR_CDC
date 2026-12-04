package com.kpr.pip.dto.response;

import com.kpr.pip.entity.Designation;
import com.kpr.pip.entity.Role;
import java.time.Instant;
import java.util.UUID;

/**
 * Safe user directory snapshot exposed strictly over {@code /api/v1/auth/internal/**}.
 */
public record InternalUserSnapshotResponse(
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
