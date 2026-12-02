package com.kpr.pip.dto.response;

import com.kpr.pip.entity.Designation;
import com.kpr.pip.entity.Role;
import com.kpr.pip.entity.User;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Public user profile representation returned by authentication and admin governance endpoints.
 */
public record UserResponse(
    UUID id,
    String name,
    String email,
    Role role,
    Designation designation,
    String department,
    Integer passingYear,
    boolean active,
    Instant createdAt
) {

    /**
     * Maps a persistent {@link User} entity to an immutable {@link UserResponse} without exposing credentials.
     */
    public static UserResponse from(User user) {
        Objects.requireNonNull(user, "user must not be null");
        return new UserResponse(
            user.getId(),
            user.getName(),
            user.getEmail(),
            user.getRole(),
            user.getDesignation(),
            user.getDepartment(),
            user.getPassingYear(),
            user.isActive(),
            user.getCreatedAt()
        );
    }
}
