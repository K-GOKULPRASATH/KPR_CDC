package com.kpr.pip.dto.request;

import com.kpr.pip.entity.Designation;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for registering a new KPR-PIP user account.
 * Role, institutional designation, and student passing-year cohort are resolved server-side
 * from the {@code @kpriet.ac.in} email pattern.
 */
public record RegisterRequest(
    @NotBlank(message = "Name is required")
    @Size(min = 2, max = 120, message = "Name must be between 2 and 120 characters")
    String name,

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid email address")
    @Size(max = 255, message = "Email must not exceed 255 characters")
    String email,

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
    String password,

    @Size(max = 100, message = "Department must not exceed 100 characters")
    String department,

    Designation designation
) {
    public RegisterRequest(String name, String email, String password, String department) {
        this(name, email, password, department, null);
    }

    public RegisterRequest {
        name = name != null ? name.trim() : null;
        email = email != null ? email.trim() : null;
        department = department != null ? department.trim() : null;
    }
}
