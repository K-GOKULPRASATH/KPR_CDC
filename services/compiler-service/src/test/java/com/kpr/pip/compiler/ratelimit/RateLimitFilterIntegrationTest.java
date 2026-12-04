package com.kpr.pip.compiler.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kpr.pip.compiler.entity.Designation;
import com.kpr.pip.compiler.entity.Role;
import com.kpr.pip.compiler.security.InternalApiKeyFilter;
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
    "kpr.rate-limit.strict.capacity=2",
    "kpr.rate-limit.strict.refill-tokens=2",
    "kpr.rate-limit.strict.refill-period-seconds=3600",
    "kpr.rate-limit.standard.capacity=4",
    "kpr.rate-limit.standard.refill-tokens=4",
    "kpr.rate-limit.standard.refill-period-seconds=3600",
    "app.internal.api-key=test-compiler-internal-key"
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
    void methodAndPathAwareTiers_getProblemIsStandardWhilePostRunAndSubmitAreStrictAndExecuteOncePerRequest() throws Exception {
        UUID studentId = UUID.randomUUID();
        String token = mintStudentToken(studentId);
        UUID nonexistentProblemId = UUID.randomUUID();

        // GET /problems/{id} -> STANDARD (cap=4), decrements by exactly 1 (FilterRegistrationBean disabled double-invoke)
        mockMvc.perform(get("/api/v1/compiler/problems/{problemId}", nonexistentProblemId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(HttpHeaders.ORIGIN, "http://localhost:3000"))
            .andExpect(status().isNotFound())
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "4"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "3"))
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
                containsString("X-RateLimit-Limit")));

        // 1st STRICT: POST /run -> 404 (remaining: 1)
        mockMvc.perform(post("/api/v1/compiler/problems/{problemId}/run", nonexistentProblemId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"language\":\"PYTHON\",\"sourceCode\":\"print(1)\",\"customStdin\":\"\"}"))
            .andExpect(status().isNotFound())
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "2"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "1"));

        // 2nd STRICT: POST /submit -> 404 (remaining: 0)
        mockMvc.perform(post("/api/v1/compiler/problems/{problemId}/submit", nonexistentProblemId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"language\":\"PYTHON\",\"sourceCode\":\"print(1)\"}"))
            .andExpect(status().isNotFound())
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "2"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "0"));

        // 3rd STRICT: POST /run -> 429 ProblemDetail
        mockMvc.perform(post("/api/v1/compiler/problems/{problemId}/run", nonexistentProblemId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"language\":\"PYTHON\",\"sourceCode\":\"print(1)\",\"customStdin\":\"\"}"))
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

        // STANDARD bucket for same user still has 2 remaining
        mockMvc.perform(get("/api/v1/compiler/problems")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "4"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "2"));
    }

    @Test
    void bypassRoutes_healthInfoOptionsAndRoleInternal_neverConsumeOrThrottle() throws Exception {
        for (int i = 0; i < 6; i++) {
            mockMvc.perform(get("/actuator/health").header("X-Forwarded-For", "198.51.100.50"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));

            mockMvc.perform(get("/actuator/info").header("X-Forwarded-For", "198.51.100.50"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));

            mockMvc.perform(options("/api/v1/compiler/problems")
                    .header("X-Forwarded-For", "198.51.100.50")
                    .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));

            mockMvc.perform(get("/api/v1/compiler/internal/summary/submissions")
                    .header(InternalApiKeyFilter.INTERNAL_API_KEY_HEADER, "test-compiler-internal-key")
                    .header("X-Forwarded-For", "198.51.100.50"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));
        }
    }

    @Test
    void forwardedHeaders_usesRightmostValidIpWhenTrustedAndIgnoresWhenDisabled() {
        RateLimitProperties untrustedProps = new RateLimitProperties();
        RateLimitFilter untrustedFilter = new RateLimitFilter(
            untrustedProps,
            new TokenBucketRateLimiter(untrustedProps),
            objectMapper
        );
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/compiler/problems/1/run");
        request.addHeader("X-Forwarded-For", "203.0.113.10");
        request.setRemoteAddr("10.0.5.9");
        assertThat(untrustedFilter.resolveClientKey(request)).isEqualTo("ip:10.0.5.9");

        assertThat(RateLimitFilter.extractRightmostValidIp("203.0.113.1, 198.51.100.99"))
            .isEqualTo("198.51.100.99");
        assertThat(RateLimitFilter.extractRightmostValidIp("203.0.113.1, bad-ip")).isNull();
    }

    private static String mintStudentToken(UUID userId) {
        Instant now = Instant.now();
        return Jwts.builder()
            .issuer("kpr-pip-auth")
            .subject(userId.toString())
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(300)))
            .claim("email", "coder." + userId + "@kpriet.ac.in")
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
