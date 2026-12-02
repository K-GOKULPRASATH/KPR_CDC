package com.kpr.pip.service;

import com.kpr.pip.dto.request.LoginRequest;
import com.kpr.pip.dto.request.LogoutRequest;
import com.kpr.pip.dto.request.RefreshTokenRequest;
import com.kpr.pip.dto.request.RegisterRequest;
import com.kpr.pip.dto.response.AuthResponse;
import com.kpr.pip.dto.response.UserResponse;
import java.util.UUID;

/**
 * Core authentication application service handling registration, login, token rotation, logout, and profile lookup.
 */
public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);

    AuthResponse refresh(RefreshTokenRequest request);

    void logout(LogoutRequest request);

    UserResponse getCurrentUser(UUID userId);
}
