package com.kpr.pip.service;

import com.kpr.pip.dto.request.UpdateUserAccessRequest;
import com.kpr.pip.dto.response.UserResponse;
import com.kpr.pip.entity.Designation;
import com.kpr.pip.entity.Role;
import com.kpr.pip.entity.User;
import com.kpr.pip.exception.FieldValidationException;
import com.kpr.pip.exception.RoleRegistrationRestrictedException;
import com.kpr.pip.exception.UserNotFoundException;
import com.kpr.pip.repository.RefreshTokenRepository;
import com.kpr.pip.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional implementation of {@link AdminAccessService} enabling {@code admin@kpriet.ac.in}
 * to list accounts, grant/revoke login access, and revoke active refresh token families immediately.
 */
@Service
public class AdminAccessServiceImpl implements AdminAccessService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    public AdminAccessServiceImpl(
        UserRepository userRepository,
        RefreshTokenRepository refreshTokenRepository
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> listUsers(
        Role role,
        String department,
        Integer passingYear,
        Boolean active,
        String search
    ) {
        String normalizedDept = department != null && !department.isBlank()
            ? department.trim().toLowerCase(Locale.ROOT)
            : null;
        String normalizedSearch = search != null && !search.isBlank()
            ? search.trim().toLowerCase(Locale.ROOT)
            : null;

        return userRepository.findAllByOrderByCreatedAtDesc().stream()
            .filter(user -> role == null || user.getRole() == role)
            .filter(user -> passingYear == null || passingYear.equals(user.getPassingYear()))
            .filter(user -> active == null || user.isActive() == active)
            .filter(user -> normalizedDept == null
                || user.getDepartment().toLowerCase(Locale.ROOT).equals(normalizedDept))
            .filter(user -> normalizedSearch == null
                || user.getEmail().toLowerCase(Locale.ROOT).contains(normalizedSearch)
                || user.getName().toLowerCase(Locale.ROOT).contains(normalizedSearch))
            .map(UserResponse::from)
            .toList();
    }

    @Override
    @Transactional
    public UserResponse updateUserAccess(
        UUID targetUserId,
        UUID actingAdminId,
        UpdateUserAccessRequest request
    ) {
        User user = userRepository.findById(targetUserId)
            .orElseThrow(() -> new UserNotFoundException(targetUserId));

        boolean nextActive = Boolean.TRUE.equals(request.active());

        if (targetUserId.equals(actingAdminId) && !nextActive) {
            throw new FieldValidationException(
                "active",
                "Administrators cannot revoke their own login access."
            );
        }

        if (KprietEmailPolicy.ADMIN_EMAIL.equalsIgnoreCase(user.getEmail())) {
            if (!nextActive || (request.role() != null && request.role() != Role.ADMIN)) {
                throw new RoleRegistrationRestrictedException(
                    "The primary admin@kpriet.ac.in account cannot be deactivated or demoted."
                );
            }
        }

        if (request.role() != null) {
            user.setRole(request.role());
        }
        if (request.designation() != null) {
            validateRoleDesignationAlignment(user.getRole(), request.designation());
            user.setDesignation(request.designation());
        }
        if (request.department() != null && !request.department().isBlank()) {
            user.setDepartment(request.department().trim());
        }
        if (request.passingYear() != null) {
            user.setPassingYear(request.passingYear());
        }

        user.setActive(nextActive);
        User saved = userRepository.save(user);

        if (!nextActive) {
            refreshTokenRepository.revokeAllActiveByUserId(saved.getId(), Instant.now());
        }

        return UserResponse.from(saved);
    }

    private static void validateRoleDesignationAlignment(Role role, Designation designation) {
        boolean valid = switch (role) {
            case STUDENT -> designation == Designation.REGULAR_STUDENT
                || designation == Designation.LATERAL_STUDENT;
            case STAFF -> designation == Designation.DEPARTMENT_COORDINATOR
                || designation == Designation.PLACEMENT_OFFICER
                || designation == Designation.TECHNICAL_TRAINER
                || designation == Designation.DEPARTMENT_OFFICE
                || designation == Designation.DIRECTOR_OF_PLACEMENT;
            case ADMIN -> designation == Designation.PLATFORM_ADMIN;
        };

        if (!valid) {
            throw new FieldValidationException(
                "designation",
                "Designation " + designation + " is incompatible with role " + role + "."
            );
        }
    }
}
