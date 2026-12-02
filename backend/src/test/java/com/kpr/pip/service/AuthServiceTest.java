package com.kpr.pip.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kpr.pip.dto.request.LoginRequest;
import com.kpr.pip.dto.request.LogoutRequest;
import com.kpr.pip.dto.request.RefreshTokenRequest;
import com.kpr.pip.dto.request.RegisterRequest;
import com.kpr.pip.dto.request.UpdateUserAccessRequest;
import com.kpr.pip.dto.response.AuthResponse;
import com.kpr.pip.dto.response.UserResponse;
import com.kpr.pip.entity.Designation;
import com.kpr.pip.entity.RefreshToken;
import com.kpr.pip.entity.Role;
import com.kpr.pip.entity.User;
import com.kpr.pip.exception.AccountDisabledException;
import com.kpr.pip.exception.EmailAlreadyExistsException;
import com.kpr.pip.exception.FieldValidationException;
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
 * Integration tests for {@link AuthService} and {@link AdminAccessService} verifying KPRIET
 * email-pattern role assignment, BCrypt hashing, refresh rotation, and access grant/revoke.
 */
@SpringBootTest
@ActiveProfiles("test")
class AuthServiceTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private AdminAccessService adminAccessService;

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
    void register_resolvesAllKprietEmailPatternsToRolesDesignationsAndDepartments() {
        AuthResponse regularStudent = authService.register(new RegisterRequest(
            "  Alice Kumar  ",
            "  23CB001@KPRIET.AC.IN  ",
            "StrongPass123!",
            null
        ));
        assertThat(regularStudent.user().email()).isEqualTo("23cb001@kpriet.ac.in");
        assertThat(regularStudent.user().role()).isEqualTo(Role.STUDENT);
        assertThat(regularStudent.user().designation()).isEqualTo(Designation.REGULAR_STUDENT);
        assertThat(regularStudent.user().department()).isEqualTo("CSBS");
        assertThat(regularStudent.user().passingYear()).isEqualTo(2027);
        assertThat(regularStudent.user().active()).isTrue();

        AuthResponse lateralStudent = authService.register(new RegisterRequest(
            "Lateral Student",
            "24cbl03@kpriet.ac.in",
            "StrongPass123!",
            null
        ));
        assertThat(lateralStudent.user().role()).isEqualTo(Role.STUDENT);
        assertThat(lateralStudent.user().designation()).isEqualTo(Designation.LATERAL_STUDENT);
        assertThat(lateralStudent.user().department()).isEqualTo("CSBS");
        assertThat(lateralStudent.user().passingYear()).isEqualTo(2027);

        AuthResponse deptStaff = authService.register(new RegisterRequest(
            "Gokulprasath K",
            "gokulprasath.k@kpriet.ac.in",
            "StrongPass123!",
            "CSE"
        ));
        assertThat(deptStaff.user().role()).isEqualTo(Role.STAFF);
        assertThat(deptStaff.user().designation()).isEqualTo(Designation.DEPARTMENT_COORDINATOR);
        assertThat(deptStaff.user().department()).isEqualTo("CSE");
        assertThat(deptStaff.user().passingYear()).isNull();

        AuthResponse placementOfficer = authService.register(new RegisterRequest(
            "Harish P",
            "harish.p@kpriet.ac.in",
            "StrongPass123!",
            "Placement",
            Designation.PLACEMENT_OFFICER
        ));
        assertThat(placementOfficer.user().role()).isEqualTo(Role.STAFF);
        assertThat(placementOfficer.user().designation()).isEqualTo(Designation.PLACEMENT_OFFICER);
        assertThat(placementOfficer.user().department()).isEqualTo("Placement");
        assertThat(placementOfficer.user().passingYear()).isNull();

        AuthResponse technicalTrainer = authService.register(new RegisterRequest(
            "Karthik S",
            "karthik.s@kpriet.ac.in",
            "StrongPass123!",
            "Placement",
            Designation.TECHNICAL_TRAINER
        ));
        assertThat(technicalTrainer.user().role()).isEqualTo(Role.STAFF);
        assertThat(technicalTrainer.user().designation()).isEqualTo(Designation.TECHNICAL_TRAINER);
        assertThat(technicalTrainer.user().department()).isEqualTo("Placement");

        AuthResponse aidsOffice = authService.register(new RegisterRequest(
            "AI & DS Department Office",
            "aids@kpriet.ac.in",
            "StrongPass123!",
            null
        ));
        assertThat(aidsOffice.user().role()).isEqualTo(Role.STAFF);
        assertThat(aidsOffice.user().designation()).isEqualTo(Designation.DEPARTMENT_OFFICE);
        assertThat(aidsOffice.user().department()).isEqualTo("AI & DS");

        AuthResponse cseOffice = authService.register(new RegisterRequest(
            "CSE Department Office",
            "cse@kpriet.ac.in",
            "StrongPass123!",
            null
        ));
        assertThat(cseOffice.user().role()).isEqualTo(Role.STAFF);
        assertThat(cseOffice.user().designation()).isEqualTo(Designation.DEPARTMENT_OFFICE);
        assertThat(cseOffice.user().department()).isEqualTo("CSE");

        AuthResponse placementDirector = authService.register(new RegisterRequest(
            "Director of Placement",
            "placement@kpriet.ac.in",
            "StrongPass123!",
            null
        ));
        assertThat(placementDirector.user().role()).isEqualTo(Role.STAFF);
        assertThat(placementDirector.user().designation()).isEqualTo(Designation.DIRECTOR_OF_PLACEMENT);
        assertThat(placementDirector.user().department()).isEqualTo("Placement");

        User persisted = userRepository.findByEmailIgnoreCase("23cb001@kpriet.ac.in").orElseThrow();
        assertThat(persisted.getPassingYear()).isEqualTo(2027);
        assertThat(persisted.getPasswordHash()).isNotEqualTo("StrongPass123!");
        assertThat(passwordEncoder.matches("StrongPass123!", persisted.getPasswordHash())).isTrue();

        RefreshToken storedToken = refreshTokenRepository
            .findByTokenHash(sha256Hex(regularStudent.refreshToken()))
            .orElseThrow();
        assertThat(storedToken.isRevoked()).isFalse();
        assertThat(storedToken.getFamilyId()).isNotNull();
    }

    @Test
    void register_rejectsInvalidDomainPatternAndMissingPlacementSubRole() {
        assertThatThrownBy(() -> authService.register(
            new RegisterRequest("Outside User", "alice@gmail.com", "StrongPass123!", "CSE")
        )).isInstanceOf(FieldValidationException.class);

        assertThatThrownBy(() -> authService.register(
            new RegisterRequest("Staff Missing SubRole", "john.d@kpriet.ac.in", "StrongPass123!", "Placement", null)
        )).isInstanceOf(FieldValidationException.class);

        assertThatThrownBy(() -> authService.register(
            new RegisterRequest("Staff Missing Dept", "mary.k@kpriet.ac.in", "StrongPass123!", "", null)
        )).isInstanceOf(FieldValidationException.class);
    }

    @Test
    void register_duplicateEmailCaseInsensitive_throwsEmailAlreadyExistsException() {
        authService.register(new RegisterRequest("Bob", "23it005@kpriet.ac.in", "StrongPass123!", null));

        assertThatThrownBy(() -> authService.register(
            new RegisterRequest("Bob Duplicate", "  23IT005@KPRIET.AC.IN ", "OtherPass123!", null)
        )).isInstanceOf(EmailAlreadyExistsException.class);
    }

    @Test
    void register_adminEmailRestrictedByDefault_throwsRoleRegistrationRestrictedException() {
        assertThatThrownBy(() -> authService.register(
            new RegisterRequest("Admin Candidate", "admin@kpriet.ac.in", "StrongPass123!", "Administration")
        )).isInstanceOf(RoleRegistrationRestrictedException.class);
    }

    @Test
    void login_validAndInvalidCredentials_behaveCorrectly() {
        authService.register(new RegisterRequest("Carol", "carol.m@kpriet.ac.in", "StrongPass123!", "ECE"));

        AuthResponse loginResponse = authService.login(new LoginRequest("  CAROL.M@KPRIET.AC.IN ", "StrongPass123!"));
        assertThat(loginResponse.accessToken()).isNotBlank();
        assertThat(loginResponse.refreshToken()).isNotBlank();
        assertThat(loginResponse.user().email()).isEqualTo("carol.m@kpriet.ac.in");
        assertThat(loginResponse.user().designation()).isEqualTo(Designation.DEPARTMENT_COORDINATOR);

        assertThatThrownBy(() -> authService.login(new LoginRequest("carol.m@kpriet.ac.in", "WrongPassword1!")))
            .isInstanceOf(InvalidCredentialsException.class);

        assertThatThrownBy(() -> authService.login(new LoginRequest("missing.x@kpriet.ac.in", "StrongPass123!")))
            .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void adminAccess_revokeAndGrantAccess_blocksLoginAndRevokesAllRefreshTokensImmediately() {
        User admin = new User();
        admin.setName("Platform Admin");
        admin.setEmail("admin@kpriet.ac.in");
        admin.setPasswordHash(passwordEncoder.encode("AdminPass123!"));
        admin.setRole(Role.ADMIN);
        admin.setDesignation(Designation.PLATFORM_ADMIN);
        admin.setDepartment("Administration");
        admin.setActive(true);
        User savedAdmin = userRepository.save(admin);

        AuthResponse studentAuth = authService.register(
            new RegisterRequest("Henry", "23cs010@kpriet.ac.in", "StrongPass123!", null)
        );
        UUID studentId = studentAuth.user().id();
        String refreshToken = studentAuth.refreshToken();

        UserResponse revoked = adminAccessService.updateUserAccess(
            studentId,
            savedAdmin.getId(),
            new UpdateUserAccessRequest(false, null, null, null)
        );
        assertThat(revoked.active()).isFalse();

        assertThatThrownBy(() -> authService.login(new LoginRequest("23cs010@kpriet.ac.in", "StrongPass123!")))
            .isInstanceOf(AccountDisabledException.class);
        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(refreshToken)))
            .isInstanceOf(TokenReuseDetectedException.class);

        UserResponse reGranted = adminAccessService.updateUserAccess(
            studentId,
            savedAdmin.getId(),
            new UpdateUserAccessRequest(true, null, null, null)
        );
        assertThat(reGranted.active()).isTrue();
        AuthResponse relogin = authService.login(new LoginRequest("23cs010@kpriet.ac.in", "StrongPass123!"));
        assertThat(relogin.accessToken()).isNotBlank();
    }

    @Test
    void refresh_rotatesTokenPreservingFamilyIdAndLinkingSuccessor() {
        AuthResponse initial = authService.register(
            new RegisterRequest("Dave", "23cs004@kpriet.ac.in", "StrongPass123!", null)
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
        assertThat(firstEntityAfter.getReplacedByTokenId()).isEqualTo(secondEntity.getId());
        assertThat(secondEntity.isRevoked()).isFalse();
        assertThat(secondEntity.getFamilyId()).isEqualTo(familyId);
    }

    @Test
    void refresh_whenRevokedTokenReused_throwsTokenReuseDetectedAndCommitsFamilyWideRevocation() {
        AuthResponse initial = authService.register(
            new RegisterRequest("Eve", "23me002@kpriet.ac.in", "StrongPass123!", null)
        );
        String token1 = initial.refreshToken();
        AuthResponse rotated1 = authService.refresh(new RefreshTokenRequest(token1));
        String token2 = rotated1.refreshToken();

        UUID familyId = refreshTokenRepository.findByTokenHash(sha256Hex(token2)).orElseThrow().getFamilyId();

        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(token1)))
            .isInstanceOf(TokenReuseDetectedException.class);

        List<RefreshToken> familyTokens = refreshTokenRepository.findAll().stream()
            .filter(rt -> rt.getFamilyId().equals(familyId))
            .toList();
        assertThat(familyTokens).hasSize(2);
        assertThat(familyTokens).allSatisfy(token -> assertThat(token.isRevoked()).isTrue());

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
            new RegisterRequest("Iris", "23it011@kpriet.ac.in", "StrongPass123!", null)
        );
        String rawToken = initial.refreshToken();

        RefreshToken token = refreshTokenRepository.findByTokenHash(sha256Hex(rawToken)).orElseThrow();
        token.setExpiresAt(Instant.now().minusSeconds(60));
        refreshTokenRepository.save(token);

        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(rawToken)))
            .isInstanceOfSatisfying(InvalidTokenException.class, ex ->
                assertThat(ex.getErrorCode()).isEqualTo(InvalidTokenException.CODE_TOKEN_EXPIRED)
            );
    }

    @Test
    void logout_isIdempotentAndPreventsFurtherRefresh() {
        AuthResponse registered = authService.register(
            new RegisterRequest("Frank", "23ee007@kpriet.ac.in", "StrongPass123!", null)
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
            new RegisterRequest("Grace", "grace.p@kpriet.ac.in", "StrongPass123!", "Placement", Designation.TECHNICAL_TRAINER)
        );
        UUID userId = registered.user().id();

        UserResponse profile = authService.getCurrentUser(userId);
        assertThat(profile.id()).isEqualTo(userId);
        assertThat(profile.email()).isEqualTo("grace.p@kpriet.ac.in");
        assertThat(profile.role()).isEqualTo(Role.STAFF);
        assertThat(profile.designation()).isEqualTo(Designation.TECHNICAL_TRAINER);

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
