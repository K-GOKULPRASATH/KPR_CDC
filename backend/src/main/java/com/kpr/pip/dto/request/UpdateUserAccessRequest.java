package com.kpr.pip.dto.request;

import com.kpr.pip.entity.Designation;
import com.kpr.pip.entity.Role;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Administrative request payload for granting or revoking user login access and updating role scope.
 */
public record UpdateUserAccessRequest(
    @NotNull(message = "Active status is required")
    Boolean active,

    Role role,

    Designation designation,

    @Size(min = 2, max = 100, message = "Department must be between 2 and 100 characters")
    String department,

    Integer passingYear
) {
    public UpdateUserAccessRequest(Boolean active, Role role, Designation designation, String department) {
        this(active, role, designation, department, null);
    }

    public UpdateUserAccessRequest {
        department = department != null ? department.trim() : null;
    }
}
