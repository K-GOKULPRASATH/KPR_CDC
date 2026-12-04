package com.kpr.pip.ratelimit;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kpr.pip.entity.Designation;
import com.kpr.pip.entity.Role;
import com.kpr.pip.entity.User;
import com.kpr.pip.repository.UserRepository;
import com.kpr.pip.security.InternalApiKeyFilter;
import com.kpr.pip.security.JwtService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "kpr.rate-limit.enabled=true",
    "kpr.rate-limit.trust-forwarded-headers=true",
    "kpr.rate-limit.strict.capacity=3",
    "kpr.rate-limit.strict.refill-tokens=3",
    "kpr.rate-limit.strict.refill-period-seconds=3600",
    "kpr.rate-limit.standard.capacity=6",
    "kpr.rate-limit.standard.refill-tokens=6",
    "kpr.rate-limit.standard.refill-period-seconds=3600",
    "app.internal.api-key=test-backend-internal-key"
})
class RateLimitFilterIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Test
    void strictLoginEndpoint_allowsWithinCapThenReturnsRfc7807429WithHeaders() throws Exception {
        String ip = "198.51.100.11";
        String loginBody = "{\"email\":\"unknown@kpriet.ac.in\",\"password\":\"WrongPass123!\"}";

        for (int i = 0; i < 3; i++) {
            int expectedRemaining = 2 - i;
            mockMvc.perform(post("/api/v1/auth/login")
                    .header("X-Forwarded-For", ip)
                    .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(loginBody))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "3"))
                .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, String.valueOf(expectedRemaining)))
                .andExpect(header().exists(RateLimitFilter.HEADER_RESET))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
                    containsString("X-RateLimit-Limit")));
        }

        mockMvc.perform(post("/api/v1/auth/login")
                .header("X-Forwarded-For", ip)
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody))
            .andExpect(status().isTooManyRequests())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "3"))
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "0"))
            .andExpect(header().exists(RateLimitFilter.HEADER_RESET))
            .andExpect(header().exists(RateLimitFilter.HEADER_RETRY_AFTER))
            .andExpect(jsonPath("$.type").value("https://kpr-pip.local/problems/rate-limit-exceeded"))
            .andExpect(jsonPath("$.title").value("Too Many Requests"))
            .andExpect(jsonPath("$.status").value(429))
            .andExpect(jsonPath("$.errorCode").value("RATE_LIMIT_EXCEEDED"))
            .andExpect(jsonPath("$.instance").value("/api/v1/auth/login"))
            .andExpect(jsonPath("$.timestamp").isNotEmpty())
            .andExpect(jsonPath("$.retryAfterSeconds", greaterThanOrEqualTo(1)));
    }

    @Test
    void bypassRoutes_healthJwksOptionsAndInternalApiKey_neverConsumeOrThrottle() throws Exception {
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(get("/actuator/health").header("X-Forwarded-For", "198.51.100.12"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));

            mockMvc.perform(get("/.well-known/jwks.json").header("X-Forwarded-For", "198.51.100.12"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));

            mockMvc.perform(options("/api/v1/auth/login")
                    .header("X-Forwarded-For", "198.51.100.12")
                    .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));

            mockMvc.perform(get("/api/v1/auth/internal/users")
                    .header(InternalApiKeyFilter.INTERNAL_API_KEY_HEADER, "test-backend-internal-key")
                    .header("X-Forwarded-For", "198.51.100.12"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(RateLimitFilter.HEADER_LIMIT));
        }
    }

    @Test
    void forwardedHeaders_usesRightmostValidIpAndRejectsSpoofedLeftmostOrInvalidRightmost() throws Exception {
        // Spoofed leftmost changes while rightmost real peer IP stays constant -> same bucket
        String realPeerIp = "198.51.100.25";
        String loginBody = "{\"email\":\"u@kpriet.ac.in\",\"password\":\"WrongPass123!\"}";

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                    .header("X-Forwarded-For", "203.0.113." + (i + 1) + ", " + realPeerIp)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(loginBody))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, String.valueOf(2 - i)));
        }

        // 4th attempt with another spoofed leftmost IP still hits 429 on realPeerIp
        mockMvc.perform(post("/api/v1/auth/login")
                .header("X-Forwarded-For", "203.0.113.99, " + realPeerIp)
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody))
            .andExpect(status().isTooManyRequests());

        // Invalid rightmost token must fall back to remoteAddr rather than trusting spoofed leftmost
        mockMvc.perform(post("/api/v1/auth/login")
                .header("X-Forwarded-For", "203.0.113.200, not-an-ip")
                .with(req -> {
                    req.setRemoteAddr("198.51.100.77");
                    return req;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "2"));
    }

    @Test
    void authenticatedUsers_isolatedByUserPrincipalEvenBehindSharedNatIp() throws Exception {
        User userA = persistUser("rl.a." + UUID.randomUUID() + "@kpriet.ac.in");
        User userB = persistUser("rl.b." + UUID.randomUUID() + "@kpriet.ac.in");

        String tokenA = jwtService.generateAccessToken(userA);
        String tokenB = jwtService.generateAccessToken(userB);
        String sharedCampusIp = "198.51.100.88";

        for (int i = 0; i < 6; i++) {
            mockMvc.perform(get("/api/v1/auth/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                    .header("X-Forwarded-For", sharedCampusIp))
                .andExpect(status().isOk())
                .andExpect(header().string(RateLimitFilter.HEADER_LIMIT, "6"))
                .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, String.valueOf(5 - i)));
        }

        // User A exhausted on STANDARD (6/6)
        mockMvc.perform(get("/api/v1/auth/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                .header("X-Forwarded-For", sharedCampusIp))
            .andExpect(status().isTooManyRequests());

        // User B behind the exact same campus NAT IP still has full 6/6 STANDARD budget
        mockMvc.perform(get("/api/v1/auth/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB)
                .header("X-Forwarded-For", sharedCampusIp))
            .andExpect(status().isOk())
            .andExpect(header().string(RateLimitFilter.HEADER_REMAINING, "5"));
    }

    private User persistUser(String email) {
        User user = new User();
        user.setName("Rate Limit Test User");
        user.setEmail(email);
        user.setPasswordHash("$2a$04$7EqJtq98hPqEX7fNZaFWoOHi7mJ6f4Z5sH9J2s4x4kZ2nP5W6xG2S");
        user.setRole(Role.STUDENT);
        user.setDesignation(Designation.REGULAR_STUDENT);
        user.setDepartment("CSE");
        user.setPassingYear(2027);
        user.setActive(true);
        return userRepository.save(user);
    }
}
