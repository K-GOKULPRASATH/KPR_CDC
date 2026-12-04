package com.kpr.pip.analytics.load;

import static org.assertj.core.api.Assertions.assertThat;

import com.kpr.pip.analytics.entity.Designation;
import com.kpr.pip.analytics.entity.Role;
import io.jsonwebtoken.Jwts;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "kpr.rate-limit.enabled=true",
    "kpr.rate-limit.trust-forwarded-headers=true"
})
class AnalyticsLoadVerificationTest {

    private static final KeyPair TEST_KEY_PAIR = generateRsaKeyPair();

    @DynamicPropertySource
    static void registerJwtProperties(DynamicPropertyRegistry registry) {
        String publicBase64 = Base64.getEncoder().encodeToString(TEST_KEY_PAIR.getPublic().getEncoded());
        registry.add("app.jwt.public-key", () -> publicBase64);
    }

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build();

    @Test
    void scenario1_bypassHealthBurst_200RequestsZero429Zero5xxWithinLatencySlo() throws Exception {
        BurstResult result = runConcurrentBurst(
            200,
            20,
            index -> HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + "/actuator/health"))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build()
        );

        assertThat(result.count2xx()).isEqualTo(200);
        assertThat(result.count429()).isZero();
        assertThat(result.count5xx()).isZero();
        assertThat(result.connectionErrors()).isZero();
        assertThat(result.p95Ms()).isLessThanOrEqualTo(500.0d);
    }

    @Test
    void scenario2_strictExportEndpointBurst_60RequestsEnforcesCap10WithValid429ProblemDetail() throws Exception {
        String staffToken = mintStaffToken(UUID.randomUUID());

        BurstResult result = runConcurrentBurst(
            60,
            15,
            index -> HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + "/api/v1/analytics/exports/readiness.csv"))
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + staffToken)
                .GET()
                .build()
        );

        int non429 = result.totalResponses() - result.count429();
        assertThat(result.connectionErrors()).isZero();
        assertThat(result.count5xx()).isZero();
        assertThat(non429 + result.count429()).isEqualTo(60);
        assertThat(non429).isBetween(10, 12);
        assertThat(result.count2xx()).isEqualTo(non429);
        assertThat(result.count429()).isGreaterThanOrEqualTo(48);

        HttpResponse<String> sample429 = result.first429Response();
        assertThat(sample429).isNotNull();
        assertThat(sample429.headers().firstValue("Content-Type").orElse("")).contains("application/problem+json");
        assertThat(sample429.headers().firstValue("X-RateLimit-Limit")).hasValue("10");
        assertThat(Long.parseLong(sample429.headers().firstValue("Retry-After").orElse("0")))
            .isGreaterThanOrEqualTo(1L);

        JsonNode problem = objectMapper.readTree(sample429.body());
        assertThat(problem.path("status").asInt()).isEqualTo(429);
        assertThat(problem.path("errorCode").asString("")).isEqualTo("RATE_LIMIT_EXCEEDED");
        assertThat(problem.path("type").asString("")).isEqualTo("https://kpr-pip.local/problems/rate-limit-exceeded");
    }

    @Test
    void scenario3_multiClientIsolationOnStrictRoute_distinctPrincipalsNeverCrossThrottle() throws Exception {
        List<String> tokens = new ArrayList<>(20);
        for (int i = 0; i < 20; i++) {
            tokens.add(mintStaffToken(UUID.randomUUID()));
        }

        BurstResult result = runConcurrentBurst(
            60,
            15,
            index -> HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + "/api/v1/analytics/exports/readiness.csv"))
                .timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + tokens.get(index % 20))
                .GET()
                .build()
        );

        assertThat(result.connectionErrors()).isZero();
        assertThat(result.count5xx()).isZero();
        assertThat(result.count429()).isZero();
        assertThat(result.count2xx()).isEqualTo(60);
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + port;
    }

    private BurstResult runConcurrentBurst(
        int totalRequests,
        int concurrency,
        java.util.function.IntFunction<HttpRequest> requestFactory
    ) throws InterruptedException {
        ConcurrentLinkedQueue<Long> latenciesNanos = new ConcurrentLinkedQueue<>();
        AtomicInteger count2xx = new AtomicInteger();
        AtomicInteger count429 = new AtomicInteger();
        AtomicInteger count5xx = new AtomicInteger();
        AtomicInteger totalResponses = new AtomicInteger();
        AtomicInteger connectionErrors = new AtomicInteger();
        ConcurrentLinkedQueue<HttpResponse<String>> responses429 = new ConcurrentLinkedQueue<>();

        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneGate = new CountDownLatch(totalRequests);

        try (ExecutorService pool = Executors.newFixedThreadPool(concurrency)) {
            for (int i = 0; i < totalRequests; i++) {
                final int index = i;
                pool.submit(() -> {
                    try {
                        startGate.await();
                        long start = System.nanoTime();
                        HttpResponse<String> response = httpClient.send(
                            requestFactory.apply(index),
                            HttpResponse.BodyHandlers.ofString()
                        );
                        latenciesNanos.add(System.nanoTime() - start);
                        totalResponses.incrementAndGet();
                        int status = response.statusCode();
                        if (status >= 200 && status < 300) {
                            count2xx.incrementAndGet();
                        } else if (status == 429) {
                            count429.incrementAndGet();
                            if (responses429.size() < 3) {
                                responses429.add(response);
                            }
                        } else if (status >= 500) {
                            count5xx.incrementAndGet();
                        }
                    } catch (Exception ex) {
                        connectionErrors.incrementAndGet();
                    } finally {
                        doneGate.countDown();
                    }
                });
            }
            startGate.countDown();
            assertThat(doneGate.await(60, TimeUnit.SECONDS)).isTrue();
        }

        List<Long> sorted = new ArrayList<>(latenciesNanos);
        Collections.sort(sorted);
        double p95Ms = sorted.isEmpty() ? 0.0d : percentile(sorted, 0.95d) / 1_000_000.0d;
        return new BurstResult(
            totalResponses.get(),
            count2xx.get(),
            count429.get(),
            count5xx.get(),
            connectionErrors.get(),
            p95Ms,
            responses429.peek()
        );
    }

    private static double percentile(List<Long> sorted, double quantile) {
        int index = Math.min(sorted.size() - 1, Math.max(0, (int) Math.ceil(quantile * sorted.size()) - 1));
        return sorted.get(index);
    }

    private static String mintStaffToken(UUID userId) {
        Instant now = Instant.now();
        return Jwts.builder()
            .issuer("kpr-pip-auth")
            .subject(userId.toString())
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(300)))
            .claim("email", "staff." + userId + "@kpriet.ac.in")
            .claim("role", Role.STAFF.name())
            .claim("designation", Designation.PLACEMENT_OFFICER.name())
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

    private record BurstResult(
        int totalResponses,
        int count2xx,
        int count429,
        int count5xx,
        int connectionErrors,
        double p95Ms,
        HttpResponse<String> first429Response
    ) {
    }
}
