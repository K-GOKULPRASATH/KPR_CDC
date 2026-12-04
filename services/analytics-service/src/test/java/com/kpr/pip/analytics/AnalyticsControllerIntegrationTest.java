package com.kpr.pip.analytics;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kpr.pip.analytics.dto.internal.UpstreamAttemptSummaryDto;
import com.kpr.pip.analytics.dto.internal.UpstreamPagedResponse;
import com.kpr.pip.analytics.dto.internal.UpstreamSubmissionSummaryDto;
import com.kpr.pip.analytics.dto.internal.UpstreamUserSnapshotDto;
import com.kpr.pip.analytics.entity.AttemptStatus;
import com.kpr.pip.analytics.entity.Designation;
import com.kpr.pip.analytics.entity.ProblemDifficulty;
import com.kpr.pip.analytics.entity.ProgrammingLanguage;
import com.kpr.pip.analytics.entity.Role;
import com.kpr.pip.analytics.entity.SubmissionVerdict;
import com.kpr.pip.analytics.service.UpstreamSyncClient;
import io.jsonwebtoken.Jwts;
import java.math.BigDecimal;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AnalyticsControllerIntegrationTest {

    private static KeyPair keyPair;
    private static String publicKeyBase64;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private UpstreamSyncClient upstreamSyncClient;

    @BeforeAll
    static void generateRsaKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
        publicKeyBase64 = Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded());
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("app.jwt.public-key", () -> publicKeyBase64);
        registry.add("app.jwt.issuer", () -> "kpr-pip-auth");
        registry.add("app.internal.api-key", () -> "test-analytics-internal-key");
        registry.add("analytics.sync.cooldown-seconds", () -> "60");
    }

    private String issueJwt(
        UUID userId,
        String email,
        Role role,
        Designation designation,
        String department,
        Integer passingYear
    ) {
        return Jwts.builder()
            .issuer("kpr-pip-auth")
            .subject(userId.toString())
            .id(UUID.randomUUID().toString())
            .claim("email", email)
            .claim("role", role.name())
            .claim("designation", designation.name())
            .claim("department", department)
            .claim("passingYear", passingYear)
            .issuedAt(Date.from(Instant.now()))
            .expiration(Date.from(Instant.now().plusSeconds(900)))
            .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
            .compact();
    }

    @Test
    void executesFullAnalyticsLifecycleWithDesignationRbacSyncIsolationAndCsvSafety() throws Exception {
        UUID cseRegularId = UUID.randomUUID();
        UUID cseLateralId = UUID.randomUUID();
        UUID aidsStudentId = UUID.randomUUID();
        Instant now = Instant.now();

        when(upstreamSyncClient.fetchUsers(org.mockito.ArgumentMatchers.any(), anyInt(), anyInt()))
            .thenReturn(new UpstreamPagedResponse<>(
                List.of(
                    new UpstreamUserSnapshotDto(
                        cseRegularId,
                        "=Aarav Kumar",
                        "23cs001@kpriet.ac.in",
                        Role.STUDENT,
                        Designation.REGULAR_STUDENT,
                        "CSE",
                        2027,
                        true,
                        now.minusSeconds(3600),
                        now.minusSeconds(60)
                    ),
                    new UpstreamUserSnapshotDto(
                        cseLateralId,
                        "Priya Lateral",
                        "24csl02@kpriet.ac.in",
                        Role.STUDENT,
                        Designation.LATERAL_STUDENT,
                        "CSE",
                        2027,
                        true,
                        now.minusSeconds(3600),
                        now.minusSeconds(60)
                    ),
                    new UpstreamUserSnapshotDto(
                        aidsStudentId,
                        "Vikram AI",
                        "23ad009@kpriet.ac.in",
                        Role.STUDENT,
                        Designation.REGULAR_STUDENT,
                        "AI & DS",
                        2027,
                        true,
                        now.minusSeconds(3600),
                        now.minusSeconds(60)
                    )
                ),
                0,
                200,
                3,
                1
            ));

        when(upstreamSyncClient.fetchAttempts(org.mockito.ArgumentMatchers.any(), anyInt(), anyInt()))
            .thenReturn(new UpstreamPagedResponse<>(
                List.of(
                    new UpstreamAttemptSummaryDto(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "Aptitude Mock 1",
                        "ALL",
                        cseRegularId,
                        "23cs001@kpriet.ac.in",
                        "CSE",
                        2027,
                        Designation.REGULAR_STUDENT,
                        AttemptStatus.SUBMITTED,
                        new BigDecimal("18.00"),
                        new BigDecimal("20.00"),
                        new BigDecimal("90.00"),
                        true,
                        0,
                        now.minusSeconds(1800),
                        now.minusSeconds(900),
                        now.minusSeconds(900)
                    ),
                    new UpstreamAttemptSummaryDto(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "Aptitude Mock 1",
                        "ALL",
                        aidsStudentId,
                        "23ad009@kpriet.ac.in",
                        "AI & DS",
                        2027,
                        Designation.REGULAR_STUDENT,
                        AttemptStatus.ELIMINATED,
                        new BigDecimal("5.00"),
                        new BigDecimal("20.00"),
                        new BigDecimal("25.00"),
                        false,
                        3,
                        now.minusSeconds(1800),
                        now.minusSeconds(900),
                        now.minusSeconds(900)
                    )
                ),
                0,
                200,
                2,
                1
            ));

        when(upstreamSyncClient.fetchSubmissions(org.mockito.ArgumentMatchers.any(), anyInt(), anyInt()))
            .thenThrow(new RuntimeException("compiler-service sleeping"));

        String placementJwt = issueJwt(
            UUID.randomUUID(),
            "placement@kpriet.ac.in",
            Role.STAFF,
            Designation.PLACEMENT_OFFICER,
            "PLACEMENT",
            null
        );
        String directorJwt = issueJwt(
            UUID.randomUUID(),
            "director@kpriet.ac.in",
            Role.STAFF,
            Designation.DIRECTOR_OF_PLACEMENT,
            "PLACEMENT",
            null
        );
        String cseCoordJwt = issueJwt(
            UUID.randomUUID(),
            "harish.p@kpriet.ac.in",
            Role.STAFF,
            Designation.DEPARTMENT_COORDINATOR,
            "CSE",
            null
        );
        String cseStudentJwt = issueJwt(
            cseRegularId,
            "23cs001@kpriet.ac.in",
            Role.STUDENT,
            Designation.REGULAR_STUDENT,
            "CSE",
            2027
        );

        // 1. Trigger sync (AUTH + APTITUDE succeed while COMPILER simulates cold-start failure -> partial resilience)
        mockMvc.perform(post("/api/v1/analytics/sync")
                .header("Authorization", "Bearer " + placementJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.dataFreshness.sources[?(@.source=='AUTH')].status").value("SUCCEEDED"))
            .andExpect(jsonPath("$.dataFreshness.sources[?(@.source=='APTITUDE')].status").value("SUCCEEDED"))
            .andExpect(jsonPath("$.dataFreshness.sources[?(@.source=='COMPILER')].status").value("FAILED"));

        // 2. Second immediate sync hits 429 cooldown with Retry-After header
        mockMvc.perform(post("/api/v1/analytics/sync")
                .header("Authorization", "Bearer " + placementJwt))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists("Retry-After"))
            .andExpect(jsonPath("$.errorCode").value("SYNC_COOLDOWN_ACTIVE"));

        // 3. Student sees own readiness + anonymized cohort benchmarks (zero peer PII like Priya Lateral)
        mockMvc.perform(get("/api/v1/analytics/me/readiness")
                .header("Authorization", "Bearer " + cseStudentJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.profile.studentEmail").value("23cs001@kpriet.ac.in"))
            .andExpect(jsonPath("$.cohortBenchmarks.cohortSize").value(2))
            .andExpect(content().string(not(containsString("24csl02@kpriet.ac.in"))))
            .andExpect(content().string(not(containsString("23ad009@kpriet.ac.in"))));

        // Student cannot access staff overview or exports
        mockMvc.perform(get("/api/v1/analytics/overview")
                .header("Authorization", "Bearer " + cseStudentJwt))
            .andExpect(status().isForbidden());

        // 4. Department Coordinator is strictly scoped to CSE and cannot query AI & DS or ALL
        mockMvc.perform(get("/api/v1/analytics/overview")
                .header("Authorization", "Bearer " + cseCoordJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalStudents").value(2))
            .andExpect(jsonPath("$.scopeDepartment").value("CSE"));

        mockMvc.perform(get("/api/v1/analytics/students")
                .param("department", "AI & DS")
                .header("Authorization", "Bearer " + cseCoordJwt))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.errorCode").value("DEPARTMENT_SCOPE_VIOLATION"));

        // 5. Placement Officer creates drive, generates shortlist, and Director updates readiness config
        MvcResult driveResult = mockMvc.perform(post("/api/v1/analytics/drives")
                .header("Authorization", "Bearer " + placementJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "companyName": "Acme Software",
                      "roleTitle": "Graduate Engineer",
                      "eligibleDepartments": ["CSE", "AI & DS"],
                      "targetPassingYear": 2027,
                      "minReadinessScore": 40.00,
                      "minAptitudePercentage": 70.00,
                      "minCodingSolved": 0,
                      "maxProctoringStrikes": 2,
                      "excludeEliminated": true,
                      "status": "OPEN"
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();

        JsonNode driveJson = objectMapper.readTree(driveResult.getResponse().getContentAsString());
        String driveId = driveJson.get("id").asString();

        mockMvc.perform(post("/api/v1/analytics/drives/" + driveId + "/shortlists/generate")
                .header("Authorization", "Bearer " + placementJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.newlyAddedCount").value(1));

        // Department Coordinator can set SHORTLISTED on CSE student, but cannot set SELECTED
        mockMvc.perform(patch("/api/v1/analytics/drives/" + driveId + "/shortlists/" + cseRegularId)
                .header("Authorization", "Bearer " + cseCoordJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "stage": "SHORTLISTED",
                      "reviewerNotes": "Recommended by CSE dept"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.stage").value("SHORTLISTED"));

        mockMvc.perform(patch("/api/v1/analytics/drives/" + driveId + "/shortlists/" + cseRegularId)
                .header("Authorization", "Bearer " + cseCoordJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "stage": "SELECTED"
                    }
                    """))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.errorCode").value("INVALID_SHORTLIST_TRANSITION"));

        // 6. Placement Officer cannot modify readiness config; Director of Placement can
        String configBody = """
            {
              "name": "Cycle 2027",
              "department": "ALL",
              "aptitudeWeight": 50.00,
              "codingWeight": 40.00,
              "consistencyWeight": 10.00,
              "minAptitudeTests": 1,
              "minCodingSolved": 2,
              "readyThresholdScore": 65.00,
              "developingThresholdScore": 35.00
            }
            """;

        mockMvc.perform(put("/api/v1/analytics/config/readiness")
                .header("Authorization", "Bearer " + placementJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content(configBody))
            .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/analytics/config/readiness")
                .header("Authorization", "Bearer " + directorJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content(configBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.aptitudeWeight").value(50.00));

        // 7. Streaming CSV export neutralizes leading '=' DDE formula in student name
        MvcResult asyncCsvResult = mockMvc.perform(get("/api/v1/analytics/exports/readiness.csv")
                .header("Authorization", "Bearer " + cseCoordJwt))
            .andExpect(request().asyncStarted())
            .andReturn();

        MvcResult csvResult = mockMvc.perform(asyncDispatch(asyncCsvResult))
            .andExpect(status().isOk())
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andReturn();

        String csvBody = csvResult.getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(csvBody.contains("\"'=Aarav Kumar\""));
        org.junit.jupiter.api.Assertions.assertFalse(csvBody.contains("23ad009@kpriet.ac.in"));

        // 8. Director can inspect audit logs (including CSV_EXPORTED)
        mockMvc.perform(get("/api/v1/analytics/audit-logs")
                .param("action", "CSV_EXPORTED")
                .header("Authorization", "Bearer " + directorJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content", hasSize(1)));
    }
}
