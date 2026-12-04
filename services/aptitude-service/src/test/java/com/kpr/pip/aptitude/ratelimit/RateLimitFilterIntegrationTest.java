package com.kpr.pip.aptitude.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kpr.pip.aptitude.entity.Designation;
import com.kpr.pip.aptitude.entity.Role;
import com.kpr.pip.aptitude.security.InternalApiKeyFilter;
import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "kpr.rate-limit.enabled=true",
    "kpr.rate-limit.trust-forwarded-headers=true",
    "kpr.rate-limit.strict.capacity=3",
    "kpr.rate-limit.strict.refill-tokens=3",
    "kpr.rate-limit.strict.refill-period-seconds=3600",
    "kpr.rate-limit.standard.capacity=5",
    "kpr.rate-limit.standard.refill-tokens=5",
    "kpr.rate-limit.standard.refill-period-seconds=3600",
    "app.internal.api-key=test-aptitude-internal-key"
})
class RateLimitFilterIntegrationTest {

    private static final KeyPair TEST_KEY_PAIR = generateRsaKeyPair();

    @DynamicPropertySource
    static void registerJwtProperties(DynamicPropertyRegistry registry) {
        String publicBase64 = Base64.getEncoder().encodeToString(TEST_KEY_PAIR.getPublic().getEncoded());
        registry.add("app.jwt.public-key", () -> publicBase64);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void strictAttemptRoutes_shareStrictTierAndReturn429ProblemDetailWhileStandardRemainsIsolated() throws Exception {
        UUID studentId = UUID.randomUUID();
        String token = mintStudentToken(studentId);
        UUID nonexistentTestId = UUID.randomUUID();
        UUID nonexistentAttemptId = UUID.randomUUID();

        // 1st STRICT: start attempt -> 404 (not rate-limited)
        mockMvc.perform(post("/api/v1/aptitude/tests/{testId}/attempts/start", nonexistentTestId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"consentAccepted\":true,\"systemCheckPassed\":true,\"roomScanPassed\":true}"))
            .andExpect(status().isNotFound())
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "3"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "2"));

        // 2nd STRICT: proctoring-events -> 404
        mockMvc.perform(post("/api/v1/aptitude/attempts/{attemptId}/proctoring-events", nonexistentAttemptId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"clientEventId\":\"" + UUID.randomUUID()
                    + "\",\"eventType\":\"VISIBILITY_CHANGE\",\"severity\":\"WARNING\",\"detail\":\"tab switch\"}"))
            .andExpect(status().isNotFound())
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "3"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "1"));

        // 3rd STRICT: submit -> 404
        mockMvc.perform(post("/api/v1/aptitude/attempts/{attemptId}/submit", nonexistentAttemptId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isNotFound())
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "3"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "0"));

        // 4th STRICT -> 429 ProblemDetail
        mockMvc.perform(post("/api/v1/aptitude/tests/{testId}/attempts/start", nonexistentTestId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"consentAccepted\":true,\"systemCheckPassed\":true,\"roomScanPassed\":true}"))
            .andExpect(status().isTooManyRequests())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "3"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "0"))
            .andExpect(header().exists(RateLimitFilter.HEADER_RESET))
            .andExpect(header().exists(RateLimitFilter.HEADER_RETRY_AFTER))
            .andExpect(jsonPath("$.type").value("https://kpr-pip.local/problems/rate-limit-exceeded"))
            .andExpect(jsonPath("$.status").value(429))
            .andExpect(jsonPath("$.errorCode").value("RATE_LIMIT_EXCEEDED"))
            .andExpect(jsonPath("$.retryAfterSeconds", greaterThanOrEqualTo(1)));

        // Same user on GET /api/v1/aptitude/tests (STANDARD tier) still succeeds with limit=5
        mockMvc.perform(get("/api/v1/aptitude/tests")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "5"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "4"));
    }

    @Test
    void bypassRoutes_healthOptionsAndRoleInternal_bypassRateLimitHeadersAndCounters() throws Exception {
        for (int i = 0; i < 8; i++) {
            mockMvc.perform(get("/actuator/health").header("X-Forwarded-For", "198.51.100.40"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));

            mockMvc.perform(options("/api/v1/aptitude/tests")
                    .header("X-Forwarded-For", "198.51.100.40")
                    .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));

            mockMvc.perform(get("/api/v1/aptitude/internal/summary/attempts")
                    .header(InternalApiKeyFilter.INTERNAL_API_KEY_HEADER, "test-aptitude-internal-key")
                    .header("X-Forwarded-For", "198.51.100.40"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));
        }
    }

    @Test
    void forwardedHeadersDisabledByDefault_ignoresXForwardedForAndUsesRemoteAddr() {
        RateLimitProperties untrustedProps = new RateLimitProperties();
        assertThat(untrustedProps.trustForwardedHeaders()).isFalse();
        RateLimitFilter untrustedFilter = new RateLimitFilter(
            untrustedProps,
            new TokenBucketRateLimiter(untrustedProps),
            objectMapper
        );

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/aptitude/tests");
        request.addHeader("X-Forwarded-For", "203.0.113.55");
        request.setRemoteAddr("10.20.30.40");

        assertThat(untrustedFilter.resolveClientKey(request)).isEqualTo("ip:10.20.30.40");
    }

    private static String mintStudentToken(UUID userId) {
        Instant now = Instant.now();
        return Jwts.builder()
            .issuer("kpr-pip-auth")
            .subject(userId.toString())
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(300)))
            .claim("email", "student." + userId + "@kpriet.ac.in")
            .claim("role", Role.STUDENT.name())
            .claim("designation", Designation.REGULAR_STUDENT.name())
            .claim("department", "CSE")
            .claim("passingYear", 2027)
            .signWith(TEST_KEY_PAIR.getPrivate(), Jwts.SIG.RS256)
            .compact();
    }

    private static KeyPair generateRsaKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
