package com.kpr.pip.service;

import com.kpr.pip.dto.request.UpdateUserAccessRequest;
import com.kpr.pip.dto.response.UserResponse;
import com.kpr.pip.entity.Role;
import java.util.List;
import java.util.UUID;

/**
 * Administrative service for inspecting institutional accounts and granting or revoking access.
 */
public interface AdminAccessService {

    List<UserResponse> listUsers(Role role, String department, Integer passingYear, Boolean active, String search);

    UserResponse updateUserAccess(UUID targetUserId, UUID actingAdminId, UpdateUserAccessRequest request);
}
