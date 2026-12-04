package com.kpr.pip.aptitude.ratelimit;

import com.kpr.pip.aptitude.security.AptitudeUserPrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.server.PathContainer;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;
import tools.jackson.databind.ObjectMapper;

/**
 * Per-request token-bucket rate-limiting filter executing inside Spring Security after authentication
 * and CORS processing, enforcing method- and path-aware {@link RateLimitTier} policies.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    public static final String HEADER_LIMIT = "X-RateLimit-Limit";
    public static final String HEADER_REMAINING = "X-RateLimit-Remaining";
    public static final String HEADER_RESET = "X-RateLimit-Reset";
    public static final String HEADER_RETRY_AFTER = "Retry-After";
    public static final URI PROBLEM_TYPE = URI.create("https://kpr-pip.local/problems/rate-limit-exceeded");

    private static final int MAX_IP_LENGTH = 64;
    private static final Pattern IPV4_PATTERN = Pattern.compile(
        "^(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)(\\.(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)){3}$"
    );
    private static final Pattern HEX_GROUP_PATTERN = Pattern.compile("^[0-9a-fA-F]{1,4}$");

    private final RateLimitProperties properties;
    private final TokenBucketRateLimiter rateLimiter;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final List<PathPattern> bypassPatterns;
    private final List<RouteRule> strictRules;

    @Autowired
    public RateLimitFilter(
        RateLimitProperties properties,
        TokenBucketRateLimiter rateLimiter,
        ObjectMapper objectMapper
    ) {
        this(properties, rateLimiter, objectMapper, Clock.systemUTC());
    }

    public RateLimitFilter(
        RateLimitProperties properties,
        TokenBucketRateLimiter rateLimiter,
        ObjectMapper objectMapper,
        Clock clock
    ) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.rateLimiter = Objects.requireNonNull(rateLimiter, "rateLimiter must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");

        PathPatternParser parser = new PathPatternParser();
        this.bypassPatterns = List.of(
            parser.parse("/actuator/health"),
            parser.parse("/actuator/health/**"),
            parser.parse("/actuator/info"),
            parser.parse("/.well-known/jwks.json"),
            parser.parse("/error")
        );
        this.strictRules = List.of(
            new RouteRule(HttpMethod.POST, parser.parse("/api/v1/aptitude/tests/*/attempts/start")),
            new RouteRule(HttpMethod.POST, parser.parse("/api/v1/aptitude/attempts/*/submit")),
            new RouteRule(HttpMethod.POST, parser.parse("/api/v1/aptitude/attempts/*/proctoring-events"))
        );
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        RateLimitTier tier = resolveTier(request);
        if (tier == RateLimitTier.BYPASS) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientKey = resolveClientKey(request);
        RateLimitDecision decision = rateLimiter.tryConsume(tier, clientKey);

        response.setHeader(HEADER_LIMIT, String.valueOf(decision.limit()));
        response.setHeader(HEADER_REMAINING, String.valueOf(decision.remaining()));
        response.setHeader(HEADER_RESET, String.valueOf(decision.resetEpochSeconds()));

        if (!decision.allowed()) {
            writeTooManyRequests(request, response, decision);
            return;
        }

        filterChain.doFilter(request, response);
    }

    RateLimitTier resolveTier(HttpServletRequest request) {
        if (!properties.enabled()) {
            return RateLimitTier.BYPASS;
        }
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return RateLimitTier.BYPASS;
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (isInternalAuthenticated(authentication)) {
            return RateLimitTier.BYPASS;
        }

        PathContainer path = PathContainer.parsePath(extractApplicationPath(request));
        for (PathPattern bypassPattern : bypassPatterns) {
            if (bypassPattern.matches(path)) {
                return RateLimitTier.BYPASS;
            }
        }

        for (RouteRule rule : strictRules) {
            if (rule.matches(request.getMethod(), path)) {
                return RateLimitTier.STRICT;
            }
        }

        return RateLimitTier.STANDARD;
    }

    String resolveClientKey(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (isNonAnonymousAuthenticated(authentication)) {
            Object principal = authentication.getPrincipal();
            if (principal instanceof AptitudeUserPrincipal userPrincipal) {
                return "user:" + userPrincipal.getId();
            }
            String name = authentication.getName();
            if (name != null && !name.isBlank()) {
                return "user:" + name.trim();
            }
        }

        if (properties.trustForwardedHeaders()) {
            String forwardedFor = request.getHeader("X-Forwarded-For");
            String validatedIp = extractRightmostValidIp(forwardedFor);
            if (validatedIp != null) {
                return "ip:" + validatedIp;
            }
        }

        String remoteAddr = request.getRemoteAddr();
        return "ip:" + (remoteAddr != null && !remoteAddr.isBlank() ? remoteAddr.trim() : "unknown");
    }

    static String extractRightmostValidIp(String forwardedForHeader) {
        if (forwardedForHeader == null || forwardedForHeader.isBlank()) {
            return null;
        }
        String[] tokens = forwardedForHeader.split(",");
        for (int i = tokens.length - 1; i >= 0; i--) {
            String candidate = tokens[i].trim();
            if (!candidate.isEmpty()) {
                return isValidIpLiteral(candidate) ? candidate : null;
            }
        }
        return null;
    }

    static boolean isValidIpLiteral(String candidate) {
        if (candidate == null || candidate.isEmpty() || candidate.length() > MAX_IP_LENGTH) {
            return false;
        }
        if (IPV4_PATTERN.matcher(candidate).matches()) {
            return true;
        }
        return isValidIpv6Literal(candidate);
    }

    private static boolean isValidIpv6Literal(String candidate) {
        if (candidate.length() < 2 || !candidate.contains(":")) {
            return false;
        }
        int doubleColonIdx = candidate.indexOf("::");
        if (doubleColonIdx >= 0) {
            if (candidate.indexOf("::", doubleColonIdx + 2) >= 0) {
                return false;
            }
            String left = candidate.substring(0, doubleColonIdx);
            String right = candidate.substring(doubleColonIdx + 2);
            int leftGroups = left.isEmpty() ? 0 : countIpv6Groups(left, right.isEmpty());
            if (leftGroups < 0) {
                return false;
            }
            if (!right.isEmpty() && left.contains(".")) {
                return false;
            }
            int rightGroups = right.isEmpty() ? 0 : countIpv6Groups(right, true);
            if (rightGroups < 0) {
                return false;
            }
            return leftGroups + rightGroups <= 7;
        }
        return countIpv6Groups(candidate, true) == 8;
    }

    private static int countIpv6Groups(String segment, boolean allowTrailingIpv4) {
        if (segment.startsWith(":") || segment.endsWith(":")) {
            return -1;
        }
        String[] parts = segment.split(":", -1);
        int count = 0;
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            boolean isLast = i == parts.length - 1;
            if (isLast && allowTrailingIpv4 && part.contains(".")) {
                if (!IPV4_PATTERN.matcher(part).matches()) {
                    return -1;
                }
                count += 2;
            } else {
                if (!HEX_GROUP_PATTERN.matcher(part).matches()) {
                    return -1;
                }
                count += 1;
            }
        }
        return count;
    }

    private static boolean isInternalAuthenticated(Authentication authentication) {
        if (!isNonAnonymousAuthenticated(authentication)) {
            return false;
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if ("ROLE_INTERNAL".equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isNonAnonymousAuthenticated(Authentication authentication) {
        return authentication != null
            && authentication.isAuthenticated()
            && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private static String extractApplicationPath(HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        if (requestUri == null || requestUri.isBlank()) {
            return "/";
        }
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && requestUri.startsWith(contextPath)) {
            String stripped = requestUri.substring(contextPath.length());
            return stripped.isEmpty() ? "/" : stripped;
        }
        return requestUri;
    }

    private void writeTooManyRequests(
        HttpServletRequest request,
        HttpServletResponse response,
        RateLimitDecision decision
    ) throws IOException {
        long retryAfter = decision.retryAfterSeconds();
        response.setHeader(HEADER_RETRY_AFTER, String.valueOf(retryAfter));

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.TOO_MANY_REQUESTS,
            "Rate limit exceeded. Retry after " + retryAfter + " seconds."
        );
        problem.setType(PROBLEM_TYPE);
        problem.setTitle("Too Many Requests");

        String requestUri = request.getRequestURI();
        if (requestUri != null && !requestUri.isBlank()) {
            problem.setInstance(URI.create(requestUri));
        }

        problem.setProperty("timestamp", clock.instant());
        problem.setProperty("errorCode", "RATE_LIMIT_EXCEEDED");
        problem.setProperty("retryAfterSeconds", retryAfter);

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), problem);
    }

    private record RouteRule(HttpMethod method, PathPattern pattern) {
        boolean matches(String requestMethod, PathContainer path) {
            return method.matches(requestMethod) && pattern.matches(path);
        }
    }
}
