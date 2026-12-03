package com.kpr.pip.compiler;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kpr.pip.compiler.entity.Designation;
import com.kpr.pip.compiler.entity.Role;
import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CompilerControllerIntegrationTest {

    private static KeyPair keyPair;
    private static String publicKeyBase64;
    private static final String TEST_INTERNAL_KEY = "test-internal-compiler-secret-key";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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
        registry.add("app.internal.api-key", () -> TEST_INTERNAL_KEY);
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
    void enforcesDepartmentRbacPublishGuardsHiddenCasePrivacyAndCohortAccess() throws Exception {
        String cseCoordinatorJwt = issueJwt(
            UUID.randomUUID(),
            "harish.p@kpriet.ac.in",
            Role.STAFF,
            Designation.DEPARTMENT_COORDINATOR,
            "CSE",
            null
        );
        String placementOfficerJwt = issueJwt(
            UUID.randomUUID(),
            "placement@kpriet.ac.in",
            Role.STAFF,
            Designation.PLACEMENT_OFFICER,
            "PLACEMENT",
            null
        );
        String cse2027StudentJwt = issueJwt(
            UUID.randomUUID(),
            "23cs001@kpriet.ac.in",
            Role.STUDENT,
            Designation.REGULAR_STUDENT,
            "CSE",
            2027
        );
        String ece2027StudentJwt = issueJwt(
            UUID.randomUUID(),
            "23ec012@kpriet.ac.in",
            Role.STUDENT,
            Designation.REGULAR_STUDENT,
            "ECE",
            2027
        );

        // 1. Department Coordinator cannot author a problem for ALL or another department.
        String crossDeptPayload = """
            {
              "title": "Two Sum Cross Dept",
              "statement": "Read two ints and sum them.",
              "difficulty": "EASY",
              "department": "ALL",
              "targetPassingYear": 2027,
              "allowedLanguages": ["JAVA", "PYTHON"],
              "timeLimitMs": 2000,
              "memoryLimitMb": 256,
              "testCases": [
                {"displayOrder": 0, "stdinInput": "2 3\\n", "expectedOutput": "5", "isSample": true}
              ]
            }
            """;

        mockMvc.perform(post("/api/v1/compiler/admin/problems")
                .header("Authorization", "Bearer " + cseCoordinatorJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content(crossDeptPayload))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_OPERATION"));

        // 2. CSE Coordinator creates sample-only CSE draft, and publish rejects without a hidden test case.
        String sampleOnlyCsePayload = """
            {
              "title": "Sum Two Numbers",
              "statement": "Print sum of two integers.",
              "difficulty": "EASY",
              "department": "CSE",
              "targetPassingYear": 2027,
              "allowedLanguages": ["JAVA"],
              "timeLimitMs": 2500,
              "memoryLimitMb": 256,
              "testCases": [
                {"displayOrder": 0, "stdinInput": "4 5\\n", "expectedOutput": "9", "isSample": true}
              ]
            }
            """;

        MvcResult createOnlySampleRes = mockMvc.perform(post("/api/v1/compiler/admin/problems")
                .header("Authorization", "Bearer " + cseCoordinatorJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content(sampleOnlyCsePayload))
            .andExpect(status().isCreated())
            .andReturn();
        String draftId = objectMapper.readTree(createOnlySampleRes.getResponse().getContentAsString()).path("id").asString();

        mockMvc.perform(post("/api/v1/compiler/admin/problems/" + draftId + "/publish")
                .header("Authorization", "Bearer " + cseCoordinatorJwt))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_TEST_CASES_FOR_PUBLISH"));

        // 3. Placement Officer creates and publishes a CSE 2027 problem with 1 sample + 1 hidden case.
        String completeProblemPayload = """
            {
              "title": "Multiply Two Integers",
              "statement": "Read two integers from stdin and output their product.",
              "difficulty": "EASY",
              "department": "CSE",
              "targetPassingYear": 2027,
              "allowedLanguages": ["JAVA"],
              "timeLimitMs": 3000,
              "memoryLimitMb": 256,
              "testCases": [
                {"displayOrder": 0, "stdinInput": "3 4\\n", "expectedOutput": "12", "isSample": true, "explanation": "3 * 4 = 12", "weight": 1},
                {"displayOrder": 1, "stdinInput": "7 9\\n", "expectedOutput": "63", "isSample": false, "weight": 2}
              ]
            }
            """;

        MvcResult createdCompleteRes = mockMvc.perform(post("/api/v1/compiler/admin/problems")
                .header("Authorization", "Bearer " + placementOfficerJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content(completeProblemPayload))
            .andExpect(status().isCreated())
            .andReturn();

        JsonNode createdNode = objectMapper.readTree(createdCompleteRes.getResponse().getContentAsString());
        String problemId = createdNode.path("id").asString();

        mockMvc.perform(post("/api/v1/compiler/admin/problems/" + problemId + "/publish")
                .header("Authorization", "Bearer " + placementOfficerJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"));

        // 4. ECE student cannot inspect or submit CSE-restricted problem.
        mockMvc.perform(get("/api/v1/compiler/problems/" + problemId)
                .header("Authorization", "Bearer " + ece2027StudentJwt))
            .andExpect(status().isForbidden());

        // 5. CSE student detail exposes ONLY sampleTestCases (1 item).
        mockMvc.perform(get("/api/v1/compiler/problems/" + problemId)
                .header("Authorization", "Bearer " + cse2027StudentJwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sampleTestCases", hasSize(1)))
            .andExpect(jsonPath("$.sampleTestCases[0].stdinInput").value("3 4\n"));

        // 6. CSE student submits valid Java solution and receives masked hidden case payload.
        String submitPayload = """
            {
              "language": "JAVA",
              "sourceCode": "import java.util.*; public class Main { public static void main(String[] a){ Scanner s=new Scanner(System.in); System.out.println(s.nextInt()*s.nextInt()); } }"
            }
            """;

        mockMvc.perform(post("/api/v1/compiler/problems/" + problemId + "/submit")
                .header("Authorization", "Bearer " + cse2027StudentJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content(submitPayload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.verdict").value("ACCEPTED"))
            .andExpect(jsonPath("$.passedCases").value(2))
            .andExpect(jsonPath("$.totalCases").value(2))
            .andExpect(jsonPath("$.caseResults", hasSize(2)))
            .andExpect(jsonPath("$.caseResults[0].sample").value(true))
            .andExpect(jsonPath("$.caseResults[0].stdinInput").value("3 4\n"))
            .andExpect(jsonPath("$.caseResults[1].sample").value(false))
            .andExpect(jsonPath("$.caseResults[1].passed").value(true))
            .andExpect(jsonPath("$.caseResults[1].stdinInput").value(nullValue()))
            .andExpect(jsonPath("$.caseResults[1].expectedOutput").value(nullValue()))
            .andExpect(jsonPath("$.caseResults[1].actualStdout").value(nullValue()))
            .andExpect(jsonPath("$.caseResults[1].stderr").value(nullValue()));
    }

    @Test
    void protectsInternalExecuteWithApiKeyAndExecutesBatch() throws Exception {
        String payload = """
            {
              "language": "JAVA",
              "sourceCode": "import java.util.*; public class Main { public static void main(String[] a){ Scanner s=new Scanner(System.in); System.out.println(s.nextInt() + 10); } }",
              "testCases": [
                {"input": "5\\n", "expectedOutput": "15"}
              ],
              "timeoutMs": 2000
            }
            """;

        mockMvc.perform(post("/api/v1/compiler/internal/execute")
                .header("X-Internal-Api-Key", "wrong-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.errorCode").value("INVALID_INTERNAL_API_KEY"));

        mockMvc.perform(post("/api/v1/compiler/internal/execute")
                .header("X-Internal-Api-Key", TEST_INTERNAL_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACCEPTED"))
            .andExpect(jsonPath("$.results[0].passed").value(true));
    }
}
