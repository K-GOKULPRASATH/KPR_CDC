package com.kpr.pip.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kpr.pip.dto.request.LoginRequest;
import com.kpr.pip.dto.request.LogoutRequest;
import com.kpr.pip.dto.request.RefreshTokenRequest;
import com.kpr.pip.dto.request.RegisterRequest;
import com.kpr.pip.dto.response.AuthResponse;
import com.kpr.pip.dto.response.UserResponse;
import com.kpr.pip.entity.RefreshToken;
import com.kpr.pip.entity.Role;
import com.kpr.pip.entity.User;
import com.kpr.pip.exception.AccountDisabledException;
import com.kpr.pip.exception.EmailAlreadyExistsException;
import com.kpr.pip.exception.InvalidCredentialsException;
import com.kpr.pip.exception.InvalidTokenException;
import com.kpr.pip.exception.RoleRegistrationRestrictedException;
import com.kpr.pip.exception.TokenReuseDetectedException;
import com.kpr.pip.repository.RefreshTokenRepository;
import com.kpr.pip.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/**
 * Integration tests for {@link AuthService} verifying persistence, BCrypt hashing, refresh rotation,
 * and committed family-wide revocation on refresh token reuse.
 */
@SpringBootTest
@ActiveProfiles("test")
class AuthServiceTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void cleanDatabase() {
        refreshTokenRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
    }

    @Test
    void register_normalizesFieldsHashesPasswordAndIssuesTokenFamily() {
        RegisterRequest request = new RegisterRequest(
            "  Alice Kumar  ",
            "  Alice.Kumar@KPR.edu  ",
            "StrongPass123!",
            Role.STUDENT,
            "  CSE  "
        );

        AuthResponse response = authService.register(request);

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(900L);
        assertThat(response.user().name()).isEqualTo("Alice Kumar");
        assertThat(response.user().email()).isEqualTo("alice.kumar@kpr.edu");
        assertThat(response.user().role()).isEqualTo(Role.STUDENT);
        assertThat(response.user().department()).isEqualTo("CSE");

        User persisted = userRepository.findByEmailIgnoreCase("alice.kumar@kpr.edu").orElseThrow();
        assertThat(persisted.getEmail()).isEqualTo("alice.kumar@kpr.edu");
        assertThat(persisted.getName()).isEqualTo("Alice Kumar");
        assertThat(persisted.getDepartment()).isEqualTo("CSE");
        assertThat(persisted.isActive()).isTrue();
        assertThat(persisted.getPasswordHash()).isNotEqualTo("StrongPass123!");
        assertThat(passwordEncoder.matches("StrongPass123!", persisted.getPasswordHash())).isTrue();

        RefreshToken storedToken = refreshTokenRepository.findByTokenHash(sha256Hex(response.refreshToken()))
            .orElseThrow();
        assertThat(storedToken.isRevoked()).isFalse();
        assertThat(storedToken.getReplacedByTokenId()).isNull();
        assertThat(storedToken.getFamilyId()).isNotNull();
    }

    @Test
    void register_duplicateEmailCaseInsensitive_throwsEmailAlreadyExistsException() {
        authService.register(new RegisterRequest("Bob", "bob@kpr.edu", "StrongPass123!", Role.STUDENT, "IT"));

        assertThatThrownBy(() -> authService.register(
            new RegisterRequest("Bob Duplicate", "  BOB@KPR.EDU ", "OtherPass123!", Role.STAFF, "IT")
        )).isInstanceOf(EmailAlreadyExistsException.class);
    }

    @Test
    void register_adminRoleRestrictedByDefault_throwsRoleRegistrationRestrictedException() {
        assertThatThrownBy(() -> authService.register(
            new RegisterRequest("Admin Candidate", "admin@kpr.edu", "StrongPass123!", Role.ADMIN, "Placement")
        )).isInstanceOf(RoleRegistrationRestrictedException.class);
    }

    @Test
    void login_validAndInvalidCredentials_behaveCorrectly() {
        authService.register(new RegisterRequest("Carol", "carol@kpr.edu", "StrongPass123!", Role.STAFF, "ECE"));

        AuthResponse loginResponse = authService.login(new LoginRequest("  CAROL@KPR.EDU ", "StrongPass123!"));
        assertThat(loginResponse.accessToken()).isNotBlank();
        assertThat(loginResponse.refreshToken()).isNotBlank();
        assertThat(loginResponse.user().email()).isEqualTo("carol@kpr.edu");

        assertThatThrownBy(() -> authService.login(new LoginRequest("carol@kpr.edu", "WrongPassword1!")))
            .isInstanceOf(InvalidCredentialsException.class);

        assertThatThrownBy(() -> authService.login(new LoginRequest("missing@kpr.edu", "StrongPass123!")))
            .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void login_disabledAccountWithValidCredentials_throwsAccountDisabledException() {
        authService.register(new RegisterRequest("Henry", "henry@kpr.edu", "StrongPass123!", Role.STUDENT, "CSE"));

        User user = userRepository.findByEmailIgnoreCase("henry@kpr.edu").orElseThrow();
        user.setActive(false);
        userRepository.save(user);

        assertThatThrownBy(() -> authService.login(new LoginRequest("henry@kpr.edu", "StrongPass123!")))
            .isInstanceOf(AccountDisabledException.class);
    }

    @Test
    void refresh_rotatesTokenPreservingFamilyIdAndLinkingSuccessor() {
        AuthResponse initial = authService.register(
            new RegisterRequest("Dave", "dave@kpr.edu", "StrongPass123!", Role.STUDENT, "CSE")
        );
        String firstRawToken = initial.refreshToken();
        RefreshToken firstEntityBefore = refreshTokenRepository.findByTokenHash(sha256Hex(firstRawToken))
            .orElseThrow();
        UUID familyId = firstEntityBefore.getFamilyId();

        AuthResponse rotated = authService.refresh(new RefreshTokenRequest(firstRawToken));
        String secondRawToken = rotated.refreshToken();

        assertThat(secondRawToken).isNotBlank().isNotEqualTo(firstRawToken);
        assertThat(rotated.accessToken()).isNotBlank();
        assertThat(rotated.user().id()).isEqualTo(initial.user().id());

        RefreshToken firstEntityAfter = refreshTokenRepository.findById(firstEntityBefore.getId()).orElseThrow();
        RefreshToken secondEntity = refreshTokenRepository.findByTokenHash(sha256Hex(secondRawToken))
            .orElseThrow();

        assertThat(firstEntityAfter.isRevoked()).isTrue();
        assertThat(firstEntityAfter.getRevokedAt()).isNotNull();
        assertThat(firstEntityAfter.getReplacedByTokenId()).isEqualTo(secondEntity.getId());

        assertThat(secondEntity.isRevoked()).isFalse();
        assertThat(secondEntity.getRevokedAt()).isNull();
        assertThat(secondEntity.getFamilyId()).isEqualTo(familyId);
        assertThat(secondEntity.getReplacedByTokenId()).isNull();
    }

    @Test
    void refresh_whenRevokedTokenReused_throwsTokenReuseDetectedAndCommitsFamilyWideRevocation() {
        AuthResponse initial = authService.register(
            new RegisterRequest("Eve", "eve@kpr.edu", "StrongPass123!", Role.STUDENT, "MECH")
        );
        String token1 = initial.refreshToken();

        AuthResponse rotated1 = authService.refresh(new RefreshTokenRequest(token1));
        String token2 = rotated1.refreshToken();

        RefreshToken secondTokenEntity = refreshTokenRepository.findByTokenHash(sha256Hex(token2)).orElseThrow();
        assertThat(secondTokenEntity.isRevoked()).isFalse();
        UUID familyId = secondTokenEntity.getFamilyId();

        // Reuse already-rotated token1 -> must throw TokenReuseDetectedException and commit family revocation.
        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(token1)))
            .isInstanceOf(TokenReuseDetectedException.class);

        // Verify in a fresh repository read that the successor token2 is now revoked in the database.
        List<RefreshToken> familyTokens = refreshTokenRepository.findAll().stream()
            .filter(rt -> rt.getFamilyId().equals(familyId))
            .toList();
        assertThat(familyTokens).hasSize(2);
        assertThat(familyTokens).allSatisfy(token -> {
            assertThat(token.isRevoked()).isTrue();
            assertThat(token.getRevokedAt()).isNotNull();
        });

        // Presenting successor token2 must also be rejected.
        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(token2)))
            .isInstanceOf(TokenReuseDetectedException.class);
    }

    @Test
    void refresh_unknownToken_throwsInvalidTokenException() {
        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest("non-existent-refresh-token")))
            .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void refresh_expiredToken_throwsTokenExpiredAndPersistsRevocation() {
        AuthResponse initial = authService.register(
            new RegisterRequest("Iris", "iris@kpr.edu", "StrongPass123!", Role.STUDENT, "IT")
        );
        String rawToken = initial.refreshToken();

        RefreshToken token = refreshTokenRepository.findByTokenHash(sha256Hex(rawToken)).orElseThrow();
        token.setExpiresAt(Instant.now().minusSeconds(60));
        refreshTokenRepository.save(token);

        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(rawToken)))
            .isInstanceOfSatisfying(InvalidTokenException.class, ex ->
                assertThat(ex.getErrorCode()).isEqualTo(InvalidTokenException.CODE_TOKEN_EXPIRED)
            );

        RefreshToken persisted = refreshTokenRepository.findById(token.getId()).orElseThrow();
        assertThat(persisted.isRevoked()).isTrue();
        assertThat(persisted.getRevokedAt()).isNotNull();
    }

    @Test
    void logout_isIdempotentAndPreventsFurtherRefresh() {
        AuthResponse registered = authService.register(
            new RegisterRequest("Frank", "frank@kpr.edu", "StrongPass123!", Role.STUDENT, "EEE")
        );
        String refreshToken = registered.refreshToken();

        assertThatCode(() -> {
            authService.logout(new LogoutRequest(refreshToken));
            authService.logout(new LogoutRequest(refreshToken));
            authService.logout(new LogoutRequest("unknown-token"));
        }).doesNotThrowAnyException();

        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(refreshToken)))
            .isInstanceOf(TokenReuseDetectedException.class);
    }

    @Test
    void getCurrentUser_returnsProfileAndRejectsDisabledAccount() {
        AuthResponse registered = authService.register(
            new RegisterRequest("Grace", "grace@kpr.edu", "StrongPass123!", Role.STAFF, "Placement")
        );
        UUID userId = registered.user().id();

        UserResponse profile = authService.getCurrentUser(userId);
        assertThat(profile.id()).isEqualTo(userId);
        assertThat(profile.email()).isEqualTo("grace@kpr.edu");
        assertThat(profile.role()).isEqualTo(Role.STAFF);

        User user = userRepository.findById(userId).orElseThrow();
        user.setActive(false);
        userRepository.save(user);

        assertThatThrownBy(() -> authService.getCurrentUser(userId))
            .isInstanceOf(AccountDisabledException.class);
    }

    private static String sha256Hex(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
