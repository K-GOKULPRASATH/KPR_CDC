package com.kpr.pip.aptitude.security;

import com.kpr.pip.aptitude.exception.ProblemDetailFactory;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Guards {@code /api/v1/aptitude/internal/**} using constant-time shared secret verification.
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
        return !request.getRequestURI().startsWith("/api/v1/aptitude/internal/");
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
                "internal-api-disabled",
                "Service Unavailable",
                "Internal summary endpoint is disabled because INTERNAL_API_KEY is not configured.",
                "INTERNAL_API_DISABLED"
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
                "unauthorized",
                "Unauthorized",
                "Missing or invalid X-Internal-Api-Key credential.",
                "INVALID_INTERNAL_API_KEY"
            );
            return;
        }

        UsernamePasswordAuthenticationToken auth = UsernamePasswordAuthenticationToken.authenticated(
            "internal-service",
            null,
            List.of(new SimpleGrantedAuthority("ROLE_INTERNAL"))
        );
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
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
        String typeSuffix,
        String title,
        String detail,
        String errorCode
    ) throws IOException {
        ProblemDetail problem = problemDetailFactory.build(status, typeSuffix, title, detail, errorCode, request);
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), problem);
    }
}
