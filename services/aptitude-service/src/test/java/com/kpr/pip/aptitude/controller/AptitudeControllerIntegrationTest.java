package com.kpr.pip.aptitude.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kpr.pip.aptitude.dto.request.AssignCandidatesRequest;
import com.kpr.pip.aptitude.dto.request.CreateQuestionRequest;
import com.kpr.pip.aptitude.dto.request.CreateTestRequest;
import com.kpr.pip.aptitude.dto.request.LogProctoringEventRequest;
import com.kpr.pip.aptitude.dto.request.QuestionOptionRequest;
import com.kpr.pip.aptitude.dto.request.SaveAnswerRequest;
import com.kpr.pip.aptitude.dto.request.StartAttemptRequest;
import com.kpr.pip.aptitude.dto.request.SubmitAttemptRequest;
import com.kpr.pip.aptitude.dto.request.TestQuestionItemRequest;
import com.kpr.pip.aptitude.entity.AssignmentMode;
import com.kpr.pip.aptitude.entity.Designation;
import com.kpr.pip.aptitude.entity.Difficulty;
import com.kpr.pip.aptitude.entity.ProctoringEventType;
import com.kpr.pip.aptitude.entity.ProctoringSeverity;
import com.kpr.pip.aptitude.entity.QuestionCategory;
import com.kpr.pip.aptitude.entity.Role;
import com.kpr.pip.aptitude.entity.TestAttempt;
import com.kpr.pip.aptitude.repository.AttemptAnswerRepository;
import com.kpr.pip.aptitude.repository.ProctoringEventRepository;
import com.kpr.pip.aptitude.repository.QuestionRepository;
import com.kpr.pip.aptitude.repository.TestAssessmentRepository;
import com.kpr.pip.aptitude.repository.TestAssignmentRepository;
import com.kpr.pip.aptitude.repository.TestAttemptRepository;
import com.kpr.pip.aptitude.repository.TestQuestionRepository;
import io.jsonwebtoken.Jwts;
import java.math.BigDecimal;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AptitudeControllerIntegrationTest {

    private static final KeyPair TEST_KEY_PAIR = generateRsaKeyPair();

    @DynamicPropertySource
    static void registerJwtPublicKey(DynamicPropertyRegistry registry) {
        String publicBase64 = Base64.getEncoder().encodeToString(TEST_KEY_PAIR.getPublic().getEncoded());
        registry.add("app.jwt.public-key", () -> publicBase64);
        registry.add("app.jwt.issuer", () -> "kpr-pip-auth");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProctoringEventRepository proctoringEventRepository;

    @Autowired
    private AttemptAnswerRepository attemptAnswerRepository;

    @Autowired
    private TestAttemptRepository testAttemptRepository;

    @Autowired
    private TestAssignmentRepository testAssignmentRepository;

    @Autowired
    private TestQuestionRepository testQuestionRepository;

    @Autowired
    private TestAssessmentRepository testRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @BeforeEach
    void cleanDatabase() {
        proctoringEventRepository.deleteAllInBatch();
        attemptAnswerRepository.deleteAllInBatch();
        testAttemptRepository.deleteAllInBatch();
        testAssignmentRepository.deleteAllInBatch();
        testQuestionRepository.deleteAllInBatch();
        testRepository.deleteAllInBatch();
        questionRepository.deleteAllInBatch();
    }

    @Test
    void fullWorkflow_cohortAuthorizationAnswerLeakPreventionScoringAndProctoringElimination() throws Exception {
        String csbsCoordinatorToken = mintToken(
            UUID.randomUUID(),
            "gokulprasath.k@kpriet.ac.in",
            Role.STAFF,
            Designation.DEPARTMENT_COORDINATOR,
            "CSBS",
            null
        );
        String csbsOfficeToken = mintToken(
            UUID.randomUUID(),
            "csbs@kpriet.ac.in",
            Role.STAFF,
            Designation.DEPARTMENT_OFFICE,
            "CSBS",
            null
        );
        String regularCsbs2027Token = mintToken(
            UUID.randomUUID(),
            "23cb001@kpriet.ac.in",
            Role.STUDENT,
            Designation.REGULAR_STUDENT,
            "CSBS",
            2027
        );
        String lateralCsbs2027Token = mintToken(
            UUID.randomUUID(),
            "24cbl03@kpriet.ac.in",
            Role.STUDENT,
            Designation.LATERAL_STUDENT,
            "CSBS",
            2027
        );
        String cse2027Token = mintToken(
            UUID.randomUUID(),
            "23cs001@kpriet.ac.in",
            Role.STUDENT,
            Designation.REGULAR_STUDENT,
            "CSE",
            2027
        );
        String csbs2028Token = mintToken(
            UUID.randomUUID(),
            "24cb001@kpriet.ac.in",
            Role.STUDENT,
            Designation.REGULAR_STUDENT,
            "CSBS",
            2028
        );

        // Student blocked from admin endpoints (403)
        mockMvc.perform(get("/api/v1/aptitude/admin/questions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + regularCsbs2027Token))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));

        // Create two MCQ questions
        UUID q1Id = createQuestion(csbsCoordinatorToken, "Ratio Problem", 1, 2, new BigDecimal("0.50"));
        UUID q2Id = createQuestion(csbsCoordinatorToken, "Series Problem", 0, 2, new BigDecimal("0.50"));

        // Department-scoped staff cannot create a test for another department (403)
        CreateTestRequest crossDeptTest = new CreateTestRequest(
            "CSE Drive",
            "Should fail for CSBS coordinator",
            "CSE",
            2027,
            AssignmentMode.DEPARTMENT,
            30,
            30,
            2,
            new BigDecimal("50.00"),
            false,
            true,
            null,
            null,
            List.of(new TestQuestionItemRequest(q1Id, 0, null))
        );
        mockMvc.perform(post("/api/v1/aptitude/admin/tests")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + csbsCoordinatorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(crossDeptTest)))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));

        // Create and publish CSBS 2027 test
        CreateTestRequest csbsTestReq = new CreateTestRequest(
            "CSBS Batch 2027 Mock Drive",
            "Proctored aptitude round",
            "CSBS",
            2027,
            AssignmentMode.DEPARTMENT,
            30,
            30,
            2,
            new BigDecimal("50.00"),
            false,
            true,
            null,
            null,
            List.of(
                new TestQuestionItemRequest(q1Id, 0, null),
                new TestQuestionItemRequest(q2Id, 1, null)
            )
        );

        MvcResult createTestRes = mockMvc.perform(post("/api/v1/aptitude/admin/tests")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + csbsCoordinatorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(csbsTestReq)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andReturn();

        UUID testId = UUID.fromString(
            objectMapper.readTree(createTestRes.getResponse().getContentAsString()).path("id").asString()
        );

        mockMvc.perform(post("/api/v1/aptitude/admin/tests/{testId}/publish", testId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + csbsCoordinatorToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"));

        // Regular (23cb001) and Lateral (24cbl03) CSBS 2027 students see the test; CSE & 2028 do not
        mockMvc.perform(get("/api/v1/aptitude/tests")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + regularCsbs2027Token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/v1/aptitude/tests")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + lateralCsbs2027Token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/v1/aptitude/tests")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + cse2027Token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/v1/aptitude/tests/{testId}", testId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + csbs2028Token))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.errorCode").value("TEST_NOT_ASSIGNED"));

        // Pre-check incomplete blocked (422)
        mockMvc.perform(post("/api/v1/aptitude/tests/{testId}/attempts/start", testId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + regularCsbs2027Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new StartAttemptRequest(true, false, true))))
            .andExpect(status().is(422))
            .andExpect(jsonPath("$.errorCode").value("PROCTORING_PRECHECK_INCOMPLETE"));

        // Regular student starts attempt -> 201 and NO correctOptionIndex/explanation leaked
        MvcResult startRes = mockMvc.perform(post("/api/v1/aptitude/tests/{testId}/attempts/start", testId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + regularCsbs2027Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new StartAttemptRequest(true, true, true))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
            .andExpect(jsonPath("$.questions.length()").value(2))
            .andReturn();

        String startBody = startRes.getResponse().getContentAsString();
        assertThat(startBody).doesNotContain("correctOptionIndex");
        assertThat(startBody).doesNotContain("explanation");

        UUID regularAttemptId = UUID.fromString(objectMapper.readTree(startBody).path("attemptId").asString());

        // Cross-student access blocked (403)
        mockMvc.perform(put("/api/v1/aptitude/attempts/{attemptId}/answers", regularAttemptId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + lateralCsbs2027Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new SaveAnswerRequest(q1Id, 1))))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));

        // Save 1 correct (q1=1 -> +2.00) and 1 wrong (q2=1 -> -0.50) -> rawScore=1.50/4.00 = 37.50% (failed < 50%)
        mockMvc.perform(put("/api/v1/aptitude/attempts/{attemptId}/answers", regularAttemptId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + regularCsbs2027Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new SaveAnswerRequest(q1Id, 1))))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/aptitude/attempts/{attemptId}/submit", regularAttemptId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + regularCsbs2027Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                    new SubmitAttemptRequest(List.of(new SaveAnswerRequest(q2Id, 1)))
                )))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SUBMITTED"))
            .andExpect(jsonPath("$.rawScore").value(1.5))
            .andExpect(jsonPath("$.maxScore").value(4.0))
            .andExpect(jsonPath("$.percentage").value(37.5))
            .andExpect(jsonPath("$.passed").value(false))
            .andExpect(jsonPath("$.correctCount").value(1))
            .andExpect(jsonPath("$.wrongCount").value(1));

        // Lateral student starts attempt, logs raw image rejection (400), duplicate clientEventId idempotency, and elimination on 2nd strike
        MvcResult lateralStartRes = mockMvc.perform(post("/api/v1/aptitude/tests/{testId}/attempts/start", testId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + lateralCsbs2027Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new StartAttemptRequest(true, true, true))))
            .andExpect(status().isCreated())
            .andReturn();
        UUID lateralAttemptId = UUID.fromString(
            objectMapper.readTree(lateralStartRes.getResponse().getContentAsString()).path("attemptId").asString()
        );

        mockMvc.perform(put("/api/v1/aptitude/attempts/{attemptId}/answers", lateralAttemptId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + lateralCsbs2027Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new SaveAnswerRequest(q1Id, 1))))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/aptitude/attempts/{attemptId}/proctoring-events", lateralAttemptId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + lateralCsbs2027Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LogProctoringEventRequest(
                    UUID.randomUUID(),
                    ProctoringEventType.SYSTEM_EVENT,
                    ProctoringSeverity.INFO,
                    "Snapshot test",
                    Instant.now(),
                    Map.of("snapshot", "data:image/jpeg;base64,AAAA")
                ))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));

        UUID strike1EventId = UUID.randomUUID();
        LogProctoringEventRequest strike1 = new LogProctoringEventRequest(
            strike1EventId,
            ProctoringEventType.VISIBILITY_CHANGE,
            ProctoringSeverity.STRIKE,
            "Tab switched away",
            Instant.now(),
            Map.of("source", "dom-guard")
        );

        mockMvc.perform(post("/api/v1/aptitude/attempts/{attemptId}/proctoring-events", lateralAttemptId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + lateralCsbs2027Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(strike1)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.strikeCount").value(1))
            .andExpect(jsonPath("$.eliminated").value(false));

        // Replaying same clientEventId is idempotent (200 OK, strikeCount remains 1)
        mockMvc.perform(post("/api/v1/aptitude/attempts/{attemptId}/proctoring-events", lateralAttemptId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + lateralCsbs2027Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(strike1)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.strikeCount").value(1));

        // Second strike reaches maxStrikes=2 -> auto-eliminated and graded (passed=false)
        mockMvc.perform(post("/api/v1/aptitude/attempts/{attemptId}/proctoring-events", lateralAttemptId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + lateralCsbs2027Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LogProctoringEventRequest(
                    UUID.randomUUID(),
                    ProctoringEventType.MOBILE_PHONE_DETECTED,
                    ProctoringSeverity.STRIKE,
                    "Mobile phone detected",
                    Instant.now(),
                    Map.of("source", "tfjs-worker")
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.strikeCount").value(2))
            .andExpect(jsonPath("$.attemptStatus").value("ELIMINATED"))
            .andExpect(jsonPath("$.eliminated").value(true));

        // CSBS Department Office can inspect CSBS attempt report
        mockMvc.perform(get("/api/v1/aptitude/admin/attempts/{attemptId}/report", lateralAttemptId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + csbsOfficeToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.studentEmail").value("24cbl03@kpriet.ac.in"))
            .andExpect(jsonPath("$.studentPassingYear").value(2027))
            .andExpect(jsonPath("$.status").value("ELIMINATED"))
            .andExpect(jsonPath("$.passed").value(false))
            .andExpect(jsonPath("$.events.length()").value(2));
    }

    @Test
    void timerExpiration_postGraceSubmissionMarksTimedOutAndIgnoresLateAnswers() throws Exception {
        String placementToken = mintToken(
            UUID.randomUUID(),
            "harish.p@kpriet.ac.in",
            Role.STAFF,
            Designation.PLACEMENT_OFFICER,
            "Placement",
            null
        );
        String studentToken = mintToken(
            UUID.randomUUID(),
            "23cs001@kpriet.ac.in",
            Role.STUDENT,
            Designation.REGULAR_STUDENT,
            "CSE",
            2027
        );

        UUID q1Id = createQuestion(placementToken, "Timeout Q1", 0, 1, BigDecimal.ZERO);
        CreateTestRequest testReq = new CreateTestRequest(
            "Assigned Placement Test",
            "Assigned-only mode test",
            "Placement",
            null,
            AssignmentMode.ASSIGNED_ONLY,
            10,
            30,
            3,
            new BigDecimal("50.00"),
            false,
            false,
            null,
            null,
            List.of(new TestQuestionItemRequest(q1Id, 0, null))
        );

        MvcResult createRes = mockMvc.perform(post("/api/v1/aptitude/admin/tests")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + placementToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(testReq)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID testId = UUID.fromString(
            objectMapper.readTree(createRes.getResponse().getContentAsString()).path("id").asString()
        );

        mockMvc.perform(post("/api/v1/aptitude/admin/tests/{testId}/assignments", testId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + placementToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AssignCandidatesRequest(List.of("23cs001@kpriet.ac.in")))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.addedCount").value(1));

        mockMvc.perform(post("/api/v1/aptitude/admin/tests/{testId}/publish", testId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + placementToken))
            .andExpect(status().isOk());

        MvcResult startRes = mockMvc.perform(post("/api/v1/aptitude/tests/{testId}/attempts/start", testId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new StartAttemptRequest(true, false, false))))
            .andExpect(status().isCreated())
            .andReturn();
        UUID attemptId = UUID.fromString(
            objectMapper.readTree(startRes.getResponse().getContentAsString()).path("attemptId").asString()
        );

        // Force expiresAt past grace window in DB
        TestAttempt attempt = testAttemptRepository.findById(attemptId).orElseThrow();
        attempt.setExpiresAt(Instant.now().minusSeconds(120));
        testAttemptRepository.save(attempt);

        // Late submit ignores finalAnswers and marks TIMED_OUT with 0 score
        mockMvc.perform(post("/api/v1/aptitude/attempts/{attemptId}/submit", attemptId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                    new SubmitAttemptRequest(List.of(new SaveAnswerRequest(q1Id, 0)))
                )))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("TIMED_OUT"))
            .andExpect(jsonPath("$.rawScore").value(0.0))
            .andExpect(jsonPath("$.unansweredCount").value(1));
    }

    @Test
    void actuatorHealth_isPublicAndReturnsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));
    }

    private UUID createQuestion(
        String bearerToken,
        String title,
        int correctIndex,
        int marks,
        BigDecimal negativeMarks
    ) throws Exception {
        CreateQuestionRequest request = new CreateQuestionRequest(
            title,
            "Sample aptitude prompt for " + title,
            QuestionCategory.QUANTITATIVE,
            Difficulty.MEDIUM,
            List.of(
                new QuestionOptionRequest(0, "Option A"),
                new QuestionOptionRequest(1, "Option B"),
                new QuestionOptionRequest(2, "Option C"),
                new QuestionOptionRequest(3, "Option D")
            ),
            correctIndex,
            "Sample explanation",
            marks,
            negativeMarks
        );

        MvcResult result = mockMvc.perform(post("/api/v1/aptitude/admin/questions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return UUID.fromString(json.path("id").asString());
    }

    private static String mintToken(
        UUID userId,
        String email,
        Role role,
        Designation designation,
        String department,
        Integer passingYear
    ) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
            .header().keyId("test-kid").and()
            .issuer("kpr-pip-auth")
            .subject(userId.toString())
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(900)))
            .claim("email", email)
            .claim("role", role.name())
            .claim("designation", designation.name())
            .claim("department", department);
        if (passingYear != null) {
            builder.claim("passingYear", passingYear);
        }
        return builder.signWith(TEST_KEY_PAIR.getPrivate(), Jwts.SIG.RS256).compact();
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
