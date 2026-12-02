package com.kpr.pip.security;

import com.kpr.pip.entity.Role;
import com.kpr.pip.entity.User;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Immutable Spring Security {@link UserDetails} principal representing an authenticated user
 * loaded either from persistence or verified RS256 JWT claims.
 */
public final class UserPrincipal implements UserDetails {

    private static final long serialVersionUID = 1L;

    private final UUID id;
    private final String email;
    private final String passwordHash;
    private final Role role;
    private final String department;
    private final boolean active;
    private final SimpleGrantedAuthority authority;

    private UserPrincipal(
        UUID id,
        String email,
        String passwordHash,
        Role role,
        String department,
        boolean active
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.email = Objects.requireNonNull(email, "email must not be null");
        this.passwordHash = passwordHash != null ? passwordHash : "";
        this.role = Objects.requireNonNull(role, "role must not be null");
        this.department = department != null ? department : "";
        this.active = active;
        this.authority = new SimpleGrantedAuthority("ROLE_" + role.name());
    }

    public static UserPrincipal fromUser(User user) {
        Objects.requireNonNull(user, "user must not be null");
        return new UserPrincipal(
            user.getId(),
            user.getEmail(),
            user.getPasswordHash(),
            user.getRole(),
            user.getDepartment(),
            user.isActive()
        );
    }

    public static UserPrincipal fromClaims(UUID id, String email, Role role, String department) {
        return new UserPrincipal(id, email, "", role, department, true);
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

    public String getDepartment() {
        return department;
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(authority);
    }

    @Override
    public String getPassword() {
        return passwordHash;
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
        return active;
    }
}
