package com.kpr.pip.analytics.security;

import com.kpr.pip.analytics.entity.Designation;
import com.kpr.pip.analytics.entity.Role;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Immutable authenticated principal populated from verified Core Auth RS256 JWT claims,
 * exposing designation-level analytics authorization checks.
 */
public final class AnalyticsUserPrincipal implements UserDetails {

    private static final long serialVersionUID = 1L;

    private final UUID id;
    private final String email;
    private final Role role;
    private final Designation designation;
    private final String department;
    private final Integer passingYear;
    private final SimpleGrantedAuthority authority;

    public AnalyticsUserPrincipal(
        UUID id,
        String email,
        Role role,
        Designation designation,
        String department,
        Integer passingYear
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.email = Objects.requireNonNull(email, "email must not be null");
        this.role = Objects.requireNonNull(role, "role must not be null");
        this.designation = Objects.requireNonNull(designation, "designation must not be null");
        this.department = department != null ? department.trim() : "";
        this.passingYear = passingYear;
        this.authority = new SimpleGrantedAuthority("ROLE_" + role.name());
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public Role getRole() {
        return role;
    }

    public Designation getDesignation() {
        return designation;
    }

    public String getDepartment() {
        return department;
    }

    public Integer getPassingYear() {
        return passingYear;
    }

    public boolean isDepartmentScopedStaff() {
        return role == Role.STAFF
            && (designation == Designation.DEPARTMENT_COORDINATOR || designation == Designation.DEPARTMENT_OFFICE);
    }

    public boolean isCrossDepartmentStaff() {
        return role == Role.STAFF && !isDepartmentScopedStaff();
    }

    public boolean canAccessAllDepartments() {
        return role == Role.ADMIN || isCrossDepartmentStaff();
    }

    public boolean canManageDepartment(String targetDepartment) {
        if (canAccessAllDepartments()) {
            return true;
        }
        if (role != Role.STAFF || targetDepartment == null) {
            return false;
        }
        String normalizedTarget = targetDepartment.trim().toLowerCase(Locale.ROOT);
        if (normalizedTarget.equals("all")) {
            return false;
        }
        return this.department.toLowerCase(Locale.ROOT).equals(normalizedTarget);
    }

    public boolean canManagePlacementDrives() {
        return role == Role.ADMIN
            || (role == Role.STAFF
                && (designation == Designation.PLACEMENT_OFFICER || designation == Designation.DIRECTOR_OF_PLACEMENT));
    }

    public boolean canManageConfigsAndAudit() {
        return role == Role.ADMIN
            || (role == Role.STAFF && designation == Designation.DIRECTOR_OF_PLACEMENT);
    }

    public boolean canTriggerSync() {
        return role == Role.ADMIN || isCrossDepartmentStaff();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(authority);
    }

    @Override
    public String getPassword() {
        return "";
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
