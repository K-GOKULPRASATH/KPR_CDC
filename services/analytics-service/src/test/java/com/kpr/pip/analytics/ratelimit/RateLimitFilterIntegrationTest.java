package com.kpr.pip.analytics.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kpr.pip.analytics.entity.Designation;
import com.kpr.pip.analytics.entity.Role;
import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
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
    "kpr.rate-limit.strict.capacity=2",
    "kpr.rate-limit.strict.refill-tokens=2",
    "kpr.rate-limit.strict.refill-period-seconds=3600",
    "kpr.rate-limit.standard.capacity=5",
    "kpr.rate-limit.standard.refill-tokens=5",
    "kpr.rate-limit.standard.refill-period-seconds=3600"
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
    void strictSyncAndExportsRoutes_shareStrictTierAndReturn429WhileSyncStatusAndOverviewStayStandard() throws Exception {
        UUID staffId = UUID.randomUUID();
        String staffToken = mintToken(staffId, Role.STAFF, Designation.PLACEMENT_OFFICER);

        // 1st STRICT: GET /api/v1/analytics/exports/readiness.csv -> 200 OK, preserves Content-Disposition & RateLimit headers
        mockMvc.perform(get("/api/v1/analytics/exports/readiness.csv")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                .header(HttpHeaders.ORIGIN, "http://localhost:3000"))
            .andExpect(status().isOk())
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "2"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "1"))
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, allOf(
                containsString("Content-Disposition"),
                containsString("X-RateLimit-Limit")
            )));

        // 2nd STRICT: POST /api/v1/analytics/sync (from unauthenticated/student or direct IP? Use student token on separate user for POST /sync)
        String studentToken = mintToken(UUID.randomUUID(), Role.STUDENT, Designation.REGULAR_STUDENT);
        mockMvc.perform(post("/api/v1/analytics/sync")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
            .andExpect(status().isForbidden())
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "2"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "1"));

        // Exhaust staff STRICT bucket via 2nd export request -> remaining 0
        mockMvc.perform(get("/api/v1/analytics/exports/readiness.csv")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
            .andExpect(status().isOk())
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "0"));

        // 3rd STRICT for staff -> 429 ProblemDetail
        mockMvc.perform(get("/api/v1/analytics/exports/readiness.csv")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
            .andExpect(status().isTooManyRequests())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "2"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "0"))
            .andExpect(header().exists(RateLimitFilter.HEADER_RESET))
            .andExpect(header().exists(RateLimitFilter.HEADER_RETRY_AFTER))
            .andExpect(jsonPath("$.type").value("https://kpr-pip.local/problems/rate-limit-exceeded"))
            .andExpect(jsonPath("$.title").value("Too Many Requests"))
            .andExpect(jsonPath("$.status").value(429))
            .andExpect(jsonPath("$.errorCode").value("RATE_LIMIT_EXCEEDED"))
            .andExpect(jsonPath("$.retryAfterSeconds", greaterThanOrEqualTo(1)));

        // GET /api/v1/analytics/sync/status & /overview are STANDARD (cap=5) for same staff user
        mockMvc.perform(get("/api/v1/analytics/sync/status")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
            .andExpect(status().isOk())
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "5"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "4"));

        mockMvc.perform(get("/api/v1/analytics/overview")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
            .andExpect(status().isOk())
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "5"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "3"));
    }

    @Test
    void bypassRoutes_healthInfoOptionsAndInternalPrincipal_neverConsumeOrThrottle() throws Exception {
        for (int i = 0; i < 6; i++) {
            mockMvc.perform(get("/actuator/health").header("X-Forwarded-For", "198.51.100.60"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));

            mockMvc.perform(get("/actuator/info").header("X-Forwarded-For", "198.51.100.60"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));

            mockMvc.perform(options("/api/v1/analytics/overview")
                    .header("X-Forwarded-For", "198.51.100.60")
                    .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));
        }

        // Verify ROLE_INTERNAL tier bypass + untrusted X-Forwarded-For default
        RateLimitProperties defaultProps = new RateLimitProperties();
        RateLimitFilter filter = new RateLimitFilter(defaultProps, new TokenBucketRateLimiter(defaultProps), objectMapper);
        try {
            SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                    "internal-service",
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_INTERNAL"))
                )
            );
            MockHttpServletRequest internalReq = new MockHttpServletRequest("POST", "/api/v1/analytics/sync");
            assertThat(filter.resolveTier(internalReq)).isEqualTo(RateLimitTier.BYPASS);
        } finally {
            SecurityContextHolder.clearContext();
        }

        MockHttpServletRequest forwardedReq = new MockHttpServletRequest("GET", "/api/v1/analytics/exports/readiness.csv");
        forwardedReq.addHeader("X-Forwarded-For", "203.0.113.10");
        forwardedReq.setRemoteAddr("10.1.2.3");
        assertThat(filter.resolveClientKey(forwardedReq)).isEqualTo("ip:10.1.2.3");
    }

    private static String mintToken(UUID userId, Role role, Designation designation) {
        Instant now = Instant.now();
        return Jwts.builder()
            .issuer("kpr-pip-auth")
            .subject(userId.toString())
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(300)))
            .claim("email", "user." + userId + "@kpriet.ac.in")
            .claim("role", role.name())
            .claim("designation", designation.name())
            .claim("department", "Placement")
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
