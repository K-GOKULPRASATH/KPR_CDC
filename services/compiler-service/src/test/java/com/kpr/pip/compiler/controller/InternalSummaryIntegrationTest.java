package com.kpr.pip.compiler.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InternalSummaryIntegrationTest {

    private static String publicKeyBase64;
    private static final String TEST_KEY = "compiler-internal-sync-secret";

    @Autowired
    private MockMvc mockMvc;

    @BeforeAll
    static void generateKey() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair kp = generator.generateKeyPair();
        publicKeyBase64 = Base64.getEncoder().encodeToString(kp.getPublic().getEncoded());
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("app.jwt.public-key", () -> publicKeyBase64);
        registry.add("app.jwt.issuer", () -> "kpr-pip-auth");
        registry.add("app.internal.api-key", () -> TEST_KEY);
    }

    @Test
    void enforcesInternalApiKeyOnSubmissionSummaryFeed() throws Exception {
        mockMvc.perform(get("/api/v1/compiler/internal/summary/submissions"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.errorCode").value("INVALID_INTERNAL_API_KEY"));

        mockMvc.perform(get("/api/v1/compiler/internal/summary/submissions")
                .header("X-Internal-Api-Key", TEST_KEY))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());
    }
}
