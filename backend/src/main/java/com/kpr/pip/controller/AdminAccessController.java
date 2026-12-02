package com.kpr.pip.controller;

import com.kpr.pip.dto.request.UpdateUserAccessRequest;
import com.kpr.pip.dto.response.UserResponse;
import com.kpr.pip.entity.Role;
import com.kpr.pip.security.UserPrincipal;
import com.kpr.pip.service.AdminAccessService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative endpoints restricted to {@code ADMIN} ({@code admin@kpriet.ac.in})
 * for viewing accounts and granting or revoking platform access.
 */
@RestController
@RequestMapping("/api/v1/auth/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAccessController {

    private final AdminAccessService adminAccessService;

    public AdminAccessController(AdminAccessService adminAccessService) {
        this.adminAccessService = adminAccessService;
    }

    @GetMapping
    public ResponseEntity<List<UserResponse>> listUsers(
        @RequestParam(required = false) Role role,
        @RequestParam(required = false) String department,
        @RequestParam(required = false) Integer passingYear,
        @RequestParam(required = false) Boolean active,
        @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(adminAccessService.listUsers(role, department, passingYear, active, search));
    }

    @PatchMapping("/{userId}/access")
    public ResponseEntity<UserResponse> updateUserAccess(
        @PathVariable UUID userId,
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody UpdateUserAccessRequest request
    ) {
        UUID actingAdminId = principal != null ? principal.getId() : null;
        return ResponseEntity.ok(adminAccessService.updateUserAccess(userId, actingAdminId, request));
    }
}
