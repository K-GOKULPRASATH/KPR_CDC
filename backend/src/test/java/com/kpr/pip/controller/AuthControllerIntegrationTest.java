package com.kpr.pip.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kpr.pip.dto.request.LoginRequest;
import com.kpr.pip.dto.request.LogoutRequest;
import com.kpr.pip.dto.request.RefreshTokenRequest;
import com.kpr.pip.dto.request.RegisterRequest;
import com.kpr.pip.entity.RefreshToken;
import com.kpr.pip.entity.Role;
import com.kpr.pip.entity.User;
import com.kpr.pip.repository.RefreshTokenRepository;
import com.kpr.pip.repository.UserRepository;
import com.kpr.pip.security.JwtService;
import io.jsonwebtoken.Jwts;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Full-stack MockMvc integration tests for {@link AuthController}, {@link JwksController},
 * stateless RS256 security, RFC 7807 ProblemDetail responses, RBAC, and actuator health.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

    private static final KeyPair TEST_KEY_PAIR = generateRsaKeyPair();

    @DynamicPropertySource
    static void registerJwtProperties(DynamicPropertyRegistry registry) {
        String privateBase64 = Base64.getEncoder().encodeToString(TEST_KEY_PAIR.getPrivate().getEncoded());
        String publicBase64 = Base64.getEncoder().encodeToString(TEST_KEY_PAIR.getPublic().getEncoded());
        registry.add("app.jwt.private-key", () -> privateBase64);
        registry.add("app.jwt.public-key", () -> publicBase64);
        registry.add("app.jwt.allow-ephemeral-keypair", () -> "false");
    }

    @TestConfiguration
    static class TestRbacConfig {
        @Bean
        AdminOnlyTestController adminOnlyTestController() {
            return new AdminOnlyTestController();
        }
    }

    @TestComponent
    @RestController
    @RequestMapping("/api/v1/test-rbac")
    static class AdminOnlyTestController {
        @GetMapping("/admin-only")
        @PreAuthorize("hasRole('ADMIN')")
        public Map<String, String> adminOnly() {
            return Map.of("status", "ok");
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    void cleanDatabase() {
        refreshTokenRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
    }

    @Test
    void register_validStudent_returns201AndAuthResponse() throws Exception {
        RegisterRequest request = new RegisterRequest(
            "Alice Student",
            "Alice.Student@kpr.edu",
            "StrongPass123!",
            Role.STUDENT,
            "CSE"
        );

        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresIn").value(900))
            .andExpect(jsonPath("$.user.name").value("Alice Student"))
            .andExpect(jsonPath("$.user.email").value("alice.student@kpr.edu"))
            .andExpect(jsonPath("$.user.role").value("STUDENT"))
            .andExpect(jsonPath("$.user.department").value("CSE"))
            .andExpect(jsonPath("$.user.id").isNotEmpty())
            .andExpect(jsonPath("$.user.createdAt").isNotEmpty())
            .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("passwordHash");
    }

    @Test
    void register_duplicateEmailCaseInsensitive_returns409ProblemDetail() throws Exception {
        registerUser("Alice", "alice@kpr.edu", "StrongPass123!", Role.STUDENT, "CSE");

        RegisterRequest duplicate = new RegisterRequest(
            "Alice Two",
            "  ALICE@KPR.EDU ",
            "StrongPass123!",
            Role.STAFF,
            "IT"
        );

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(duplicate)))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.errorCode").value("EMAIL_ALREADY_EXISTS"))
            .andExpect(jsonPath("$.instance").value("/api/v1/auth/register"))
            .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void register_invalidFields_returns400ValidationProblemDetailWithFieldErrors() throws Exception {
        RegisterRequest invalid = new RegisterRequest("", "not-an-email", "short", null, "");

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalid)))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.fieldErrors.name").isNotEmpty())
            .andExpect(jsonPath("$.fieldErrors.email").isNotEmpty())
            .andExpect(jsonPath("$.fieldErrors.password").isNotEmpty())
            .andExpect(jsonPath("$.fieldErrors.role").isNotEmpty())
            .andExpect(jsonPath("$.fieldErrors.department").isNotEmpty());
    }

    @Test
    void register_adminRoleRestricted_returns403ProblemDetail() throws Exception {
        RegisterRequest adminRequest = new RegisterRequest(
            "Restricted Admin",
            "admin@kpr.edu",
            "StrongPass123!",
            Role.ADMIN,
            "Placement"
        );

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(adminRequest)))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.errorCode").value("ROLE_REGISTRATION_RESTRICTED"));
    }

    @Test
    void login_validCredentials_returns200AndWrongPasswordOrUnknownEmailReturnIdentical401() throws Exception {
        registerUser("Bob", "bob@kpr.edu", "StrongPass123!", Role.STAFF, "ECE");

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest("BOB@kpr.edu", "StrongPass123!"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.user.email").value("bob@kpr.edu"));

        MvcResult wrongPasswordResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest("bob@kpr.edu", "WrongPass999!"))))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"))
            .andReturn();

        MvcResult unknownEmailResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest("unknown@kpr.edu", "StrongPass123!"))))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"))
            .andReturn();

        JsonNode wrongPasswordJson = objectMapper.readTree(wrongPasswordResult.getResponse().getContentAsString());
        JsonNode unknownEmailJson = objectMapper.readTree(unknownEmailResult.getResponse().getContentAsString());
        assertThat(wrongPasswordJson.path("type").asString()).isEqualTo(unknownEmailJson.path("type").asString());
        assertThat(wrongPasswordJson.path("title").asString()).isEqualTo(unknownEmailJson.path("title").asString());
        assertThat(wrongPasswordJson.path("detail").asString()).isEqualTo(unknownEmailJson.path("detail").asString());
        assertThat(wrongPasswordJson.path("errorCode").asString()).isEqualTo(unknownEmailJson.path("errorCode").asString());
    }

    @Test
    void login_malformedJson_returns400ProblemDetail() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{malformed-json"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"));
    }

    @Test
    void login_disabledAccount_returns403AccountDisabledProblemDetail() throws Exception {
        registerUser("Henry", "henry@kpr.edu", "StrongPass123!", Role.STUDENT, "CSE");

        User user = userRepository.findByEmailIgnoreCase("henry@kpr.edu").orElseThrow();
        user.setActive(false);
        userRepository.save(user);

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest("henry@kpr.edu", "StrongPass123!"))))
            .andExpect(status().isForbidden())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.errorCode").value("ACCOUNT_DISABLED"))
            .andExpect(jsonPath("$.instance").value("/api/v1/auth/login"))
            .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void refresh_rotatesValidToken_revokesFamilyOnReuse_andRejectsUnknownToken() throws Exception {
        JsonNode registered = registerUser("Carol", "carol@kpr.edu", "StrongPass123!", Role.STUDENT, "CSE");
        String refreshToken1 = registered.path("refreshToken").asString();

        MvcResult rotatedResult = mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refreshToken1))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andReturn();

        String refreshToken2 = objectMapper.readTree(rotatedResult.getResponse().getContentAsString())
            .path("refreshToken")
            .asString();
        assertThat(refreshToken2).isNotEqualTo(refreshToken1);

        // Reuse of already-rotated refreshToken1 must trigger 401 TOKEN_REUSED and revoke the family.
        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refreshToken1))))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.errorCode").value("TOKEN_REUSED"));

        // Successor refreshToken2 must also be rejected now that its family was revoked.
        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refreshToken2))))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.errorCode").value("TOKEN_REUSED"));

        // Unknown refresh token must return 401 TOKEN_INVALID.
        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RefreshTokenRequest("totally-unknown-token"))))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.errorCode").value("TOKEN_INVALID"));
    }

    @Test
    void refresh_expiredToken_returns401TokenExpiredAndPersistsRevocation() throws Exception {
        JsonNode registered = registerUser("Frank", "frank@kpr.edu", "StrongPass123!", Role.STUDENT, "MECH");
        String refreshToken = registered.path("refreshToken").asString();

        RefreshToken token = refreshTokenRepository.findByTokenHash(sha256Hex(refreshToken)).orElseThrow();
        token.setExpiresAt(Instant.now().minusSeconds(60));
        refreshTokenRepository.save(token);

        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refreshToken))))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.errorCode").value("TOKEN_EXPIRED"))
            .andExpect(jsonPath("$.instance").value("/api/v1/auth/refresh"))
            .andExpect(jsonPath("$.timestamp").isNotEmpty());

        RefreshToken persisted = refreshTokenRepository.findById(token.getId()).orElseThrow();
        assertThat(persisted.isRevoked()).isTrue();
        assertThat(persisted.getRevokedAt()).isNotNull();
    }

    @Test
    void logout_isIdempotentAndInvalidatesSubsequentRefresh() throws Exception {
        JsonNode registered = registerUser("Dave", "dave@kpr.edu", "StrongPass123!", Role.STUDENT, "IT");
        String refreshToken = registered.path("refreshToken").asString();
        String logoutPayload = objectMapper.writeValueAsString(new LogoutRequest(refreshToken));

        mockMvc.perform(post("/api/v1/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content(logoutPayload))
            .andExpect(status().isNoContent());

        // Second logout with same token remains idempotent (204 No Content).
        mockMvc.perform(post("/api/v1/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content(logoutPayload))
            .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refreshToken))))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void me_returns200ForValidJwtAnd401ProblemDetailForMissingInvalidOrExpiredJwt() throws Exception {
        JsonNode registered = registerUser("Eve", "eve@kpr.edu", "StrongPass123!", Role.STUDENT, "CSE");
        String accessToken = registered.path("accessToken").asString();
        String userId = registered.path("user").path("id").asString();

        mockMvc.perform(get("/api/v1/auth/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(userId))
            .andExpect(jsonPath("$.email").value("eve@kpr.edu"))
            .andExpect(jsonPath("$.role").value("STUDENT"))
            .andExpect(jsonPath("$.department").value("CSE"));

        // Missing Bearer token
        mockMvc.perform(get("/api/v1/auth/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        // Invalid/tampered Bearer token
        mockMvc.perform(get("/api/v1/auth/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        // Expired Bearer token signed with the active private key
        Instant now = Instant.now();
        String expiredAccessToken = Jwts.builder()
            .header().keyId(jwtService.getKeyId()).and()
            .issuer("kpr-pip-auth")
            .subject(userId)
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(now.minusSeconds(120)))
            .expiration(Date.from(now.minusSeconds(10)))
            .claim("email", "eve@kpr.edu")
            .claim("role", Role.STUDENT.name())
            .claim("department", "CSE")
            .signWith(TEST_KEY_PAIR.getPrivate(), Jwts.SIG.RS256)
            .compact();

        mockMvc.perform(get("/api/v1/auth/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredAccessToken))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
    }

    @Test
    void jwksEndpoint_isPublicAndReturnsRsaPublicKeySet() throws Exception {
        mockMvc.perform(get("/.well-known/jwks.json"))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
            .andExpect(jsonPath("$.keys[0].alg").value("RS256"))
            .andExpect(jsonPath("$.keys[0].use").value("sig"))
            .andExpect(jsonPath("$.keys[0].kid").value(jwtService.getKeyId()))
            .andExpect(jsonPath("$.keys[0].n").isNotEmpty())
            .andExpect(jsonPath("$.keys[0].e").isNotEmpty());
    }

    @Test
    void actuatorHealth_isPublicAndReturnsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void rbacAdminOnlyEndpoint_returns403ForStudentAnd200ForAdmin() throws Exception {
        JsonNode studentAuth = registerUser("Student User", "student@kpr.edu", "StrongPass123!", Role.STUDENT, "CSE");
        String studentAccessToken = studentAuth.path("accessToken").asString();

        mockMvc.perform(get("/api/v1/test-rbac/admin-only")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAccessToken))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));

        User adminUser = new User();
        adminUser.setName("Seeded Admin");
        adminUser.setEmail("seeded.admin@kpr.edu");
        adminUser.setPasswordHash(passwordEncoder.encode("AdminPass123!"));
        adminUser.setRole(Role.ADMIN);
        adminUser.setDepartment("Placement");
        adminUser.setActive(true);
        userRepository.save(adminUser);

        MvcResult adminLoginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest("seeded.admin@kpr.edu", "AdminPass123!"))))
            .andExpect(status().isOk())
            .andReturn();

        String adminAccessToken = objectMapper.readTree(adminLoginResult.getResponse().getContentAsString())
            .path("accessToken")
            .asString();

        mockMvc.perform(get("/api/v1/test-rbac/admin-only")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAccessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ok"));
    }

    private JsonNode registerUser(
        String name,
        String email,
        String password,
        Role role,
        String department
    ) throws Exception {
        RegisterRequest request = new RegisterRequest(name, email, password, role, department);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private static String sha256Hex(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    private static KeyPair generateRsaKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("RSA KeyPairGenerator unavailable", ex);
        }
    }
}
