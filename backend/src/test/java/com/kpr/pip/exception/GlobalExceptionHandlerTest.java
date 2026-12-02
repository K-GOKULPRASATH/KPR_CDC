package com.kpr.pip.exception;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kpr.pip.controller.AuthController;
import com.kpr.pip.dto.request.RegisterRequest;
import com.kpr.pip.entity.Role;
import com.kpr.pip.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Standalone MockMvc tests for {@link GlobalExceptionHandler} verifying RFC 7807 ProblemDetail mapping
 * for infrastructure exceptions such as concurrent unique-constraint violations.
 */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;
    private AuthService authService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        authService = mock(AuthService.class);
        objectMapper = JsonMapper.builder().build();
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService))
            .setControllerAdvice(new GlobalExceptionHandler(new ProblemDetailFactory()))
            .setMessageConverters(new JacksonJsonHttpMessageConverter())
            .build();
    }

    @Test
    void handleDataIntegrityViolation_returns409EmailAlreadyExistsProblemDetail() throws Exception {
        when(authService.register(any(RegisterRequest.class)))
            .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint uk_users_email"));

        RegisterRequest request = new RegisterRequest(
            "Alice Student",
            "alice@kpr.edu",
            "StrongPass123!",
            Role.STUDENT,
            "CSE"
        );

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isConflict())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.errorCode").value("EMAIL_ALREADY_EXISTS"))
            .andExpect(jsonPath("$.title").value("Email Already Exists"))
            .andExpect(jsonPath("$.instance").value("/api/v1/auth/register"))
            .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }
}
