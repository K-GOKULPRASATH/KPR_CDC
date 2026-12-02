package com.kpr.pip.service;

import com.kpr.pip.dto.request.LoginRequest;
import com.kpr.pip.dto.request.LogoutRequest;
import com.kpr.pip.dto.request.RefreshTokenRequest;
import com.kpr.pip.dto.request.RegisterRequest;
import com.kpr.pip.dto.response.AuthResponse;
import com.kpr.pip.dto.response.UserResponse;
import com.kpr.pip.entity.Role;
import com.kpr.pip.entity.User;
import com.kpr.pip.exception.AccountDisabledException;
import com.kpr.pip.exception.EmailAlreadyExistsException;
import com.kpr.pip.exception.InvalidCredentialsException;
import com.kpr.pip.exception.RoleRegistrationRestrictedException;
import com.kpr.pip.repository.UserRepository;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional implementation of {@link AuthService}.
 */
@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenService refreshTokenService;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenProvider accessTokenProvider;
    private final boolean allowAdminRegistration;

    public AuthServiceImpl(
        UserRepository userRepository,
        RefreshTokenService refreshTokenService,
        PasswordEncoder passwordEncoder,
        AccessTokenProvider accessTokenProvider,
        @Value("${app.auth.allow-admin-registration:false}") boolean allowAdminRegistration
    ) {
        this.userRepository = userRepository;
        this.refreshTokenService = refreshTokenService;
        this.passwordEncoder = passwordEncoder;
        this.accessTokenProvider = accessTokenProvider;
        this.allowAdminRegistration = allowAdminRegistration;
    }

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        KprietEmailPolicy.ResolvedIdentity resolved = KprietEmailPolicy.resolveForRegistration(
            request.email(),
            request.department(),
            request.designation()
        );

        if (resolved.role() == Role.ADMIN && !allowAdminRegistration) {
            throw new RoleRegistrationRestrictedException(
                "Self-registration for admin@kpriet.ac.in is restricted. Provision via admin bootstrap."
            );
        }

        if (userRepository.existsByEmailIgnoreCase(resolved.normalizedEmail())) {
            throw new EmailAlreadyExistsException();
        }

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(resolved.normalizedEmail());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(resolved.role());
        user.setDesignation(resolved.designation());
        user.setDepartment(resolved.department());
        user.setPassingYear(resolved.passingYear());
        user.setActive(true);

        User savedUser = userRepository.save(user);
        return issueAuthResponse(savedUser);
    }

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null);

        // Verify password before checking account active status to avoid leaking account existence.
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        if (!user.isActive()) {
            throw new AccountDisabledException();
        }

        return issueAuthResponse(user);
    }

    @Override
    public AuthResponse refresh(RefreshTokenRequest request) {
        RefreshTokenService.RotatedRefreshToken rotated = refreshTokenService.rotateToken(request.refreshToken());
        String accessToken = accessTokenProvider.generateAccessToken(rotated.user());
        return AuthResponse.bearer(
            accessToken,
            rotated.rawToken(),
            accessTokenProvider.getAccessExpirationSeconds(),
            rotated.user()
        );
    }

    @Override
    public void logout(LogoutRequest request) {
        refreshTokenService.revokeToken(request.refreshToken());
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(UUID userId) {
        if (userId == null) {
            throw new InvalidCredentialsException("Authenticated user could not be resolved.");
        }

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new InvalidCredentialsException("Authenticated user could not be resolved."));

        if (!user.isActive()) {
            throw new AccountDisabledException();
        }

        return UserResponse.from(user);
    }

    private AuthResponse issueAuthResponse(User user) {
        String accessToken = accessTokenProvider.generateAccessToken(user);
        RefreshTokenService.IssuedRefreshToken issuedRefresh = refreshTokenService.issueNewFamily(user);
        return AuthResponse.bearer(
            accessToken,
            issuedRefresh.rawToken(),
            accessTokenProvider.getAccessExpirationSeconds(),
            user
        );
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
