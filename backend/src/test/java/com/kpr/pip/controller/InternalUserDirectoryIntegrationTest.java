package com.kpr.pip.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kpr.pip.entity.Designation;
import com.kpr.pip.entity.Role;
import com.kpr.pip.entity.User;
import com.kpr.pip.repository.UserRepository;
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
class InternalUserDirectoryIntegrationTest {

    private static final String TEST_KEY = "backend-internal-sync-secret";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("app.internal.api-key", () -> TEST_KEY);
    }

    @Test
    void enforcesInternalApiKeyAndExposesSafeUserSnapshot() throws Exception {
        User student = new User();
        student.setName("Internal Sync Student");
        student.setEmail("23cb099@kpriet.ac.in");
        student.setPasswordHash("$2a$04$hashShouldNeverLeak");
        student.setRole(Role.STUDENT);
        student.setDesignation(Designation.REGULAR_STUDENT);
        student.setDepartment("CSBS");
        student.setPassingYear(2027);
        student.setActive(true);
        userRepository.save(student);

        mockMvc.perform(get("/api/v1/auth/internal/users"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.errorCode").value("INVALID_INTERNAL_API_KEY"));

        mockMvc.perform(get("/api/v1/auth/internal/users")
                .param("role", "STUDENT")
                .header("X-Internal-Api-Key", TEST_KEY))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].email").value("23cb099@kpriet.ac.in"))
            .andExpect(content().string(not(containsString("hashShouldNeverLeak"))));
    }
}
