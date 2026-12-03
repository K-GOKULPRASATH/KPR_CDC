package com.kpr.pip.compiler.security;

import com.kpr.pip.compiler.exception.ProblemDetailFactory;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Guards {@code /api/v1/compiler/internal/**} using constant-time shared secret verification.
 * Fails closed with HTTP 503 when {@code app.internal.api-key} is unconfigured/blank.
 */
@Component
public class InternalApiKeyFilter extends OncePerRequestFilter {

    public static final String INTERNAL_API_KEY_HEADER = "X-Internal-Api-Key";

    private final byte[] expectedKeyBytes;
    private final boolean configured;
    private final ProblemDetailFactory problemDetailFactory;
    private final ObjectMapper objectMapper;

    public InternalApiKeyFilter(
        @Value("${app.internal.api-key:}") String configuredApiKey,
        ProblemDetailFactory problemDetailFactory,
        ObjectMapper objectMapper
    ) {
        String trimmed = configuredApiKey != null ? configuredApiKey.trim() : "";
        this.configured = !trimmed.isEmpty();
        this.expectedKeyBytes = trimmed.getBytes(StandardCharsets.UTF_8);
        this.problemDetailFactory = problemDetailFactory;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/v1/compiler/internal/");
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        if (!configured) {
            writeError(
                response,
                request,
                HttpStatus.SERVICE_UNAVAILABLE,
                "INTERNAL_API_DISABLED",
                "sandbox-unavailable",
                "Internal execution endpoint is disabled because INTERNAL_API_KEY is not configured."
            );
            return;
        }

        String suppliedKey = request.getHeader(INTERNAL_API_KEY_HEADER);
        byte[] suppliedBytes = suppliedKey != null
            ? suppliedKey.trim().getBytes(StandardCharsets.UTF_8)
            : new byte[0];

        if (suppliedBytes.length == 0 || !MessageDigest.isEqual(expectedKeyBytes, suppliedBytes)) {
            writeError(
                response,
                request,
                HttpStatus.UNAUTHORIZED,
                "INVALID_INTERNAL_API_KEY",
                "unauthorized",
                "Missing or invalid X-Internal-Api-Key credential."
            );
            return;
        }

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
            "internal-service",
            null,
            List.of(new SimpleGrantedAuthority("ROLE_INTERNAL"))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
        try {
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void writeError(
        HttpServletResponse response,
        HttpServletRequest request,
        HttpStatus status,
        String errorCode,
        String slug,
        String detail
    ) throws IOException {
        ProblemDetail problem = problemDetailFactory.build(status, errorCode, slug, detail, request, Map.of());
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
