package com.kpr.pip.aptitude.security;

import com.kpr.pip.aptitude.entity.Designation;
import com.kpr.pip.aptitude.entity.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwsHeader;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.Locator;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Stateless RS256 JWT verification service supporting static {@code JWT_PUBLIC_KEY}
 * and optional {@code JWKS_URI} discovery from Core Auth without ever holding a private key.
 */
@Service
public class JwtVerificationService {

    private static final Logger log = LoggerFactory.getLogger(JwtVerificationService.class);
    private static final Duration JWKS_CACHE_TTL = Duration.ofMinutes(5);
    private static final Duration UNKNOWN_KID_REFRESH_COOLDOWN = Duration.ofSeconds(30);

    public record VerifiedClaims(
        UUID userId,
        String email,
        Role role,
        Designation designation,
        String department,
        Integer passingYear,
        String jti
    ) {
    }

    private final RSAPublicKey staticPublicKey;
    private final String jwksUri;
    private final String expectedIssuer;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final Map<String, RSAPublicKey> jwksCache = new ConcurrentHashMap<>();
    private volatile Instant jwksCacheExpiresAt = Instant.EPOCH;
    private volatile Instant lastJwksRefreshAt = Instant.EPOCH;

    public JwtVerificationService(
        @Value("${app.jwt.public-key:}") String publicKeyValue,
        @Value("${app.jwt.jwks-uri:}") String jwksUri,
        @Value("${app.jwt.issuer:kpr-pip-auth}") String expectedIssuer,
        ObjectMapper objectMapper
    ) {
        if (expectedIssuer == null || expectedIssuer.isBlank()) {
            throw new IllegalArgumentException("app.jwt.issuer must not be blank.");
        }
        boolean hasPublicKey = publicKeyValue != null && !publicKeyValue.isBlank();
        boolean hasJwksUri = jwksUri != null && !jwksUri.isBlank();

        if (!hasPublicKey && !hasJwksUri) {
            throw new IllegalStateException(
                "Either app.jwt.public-key (JWT_PUBLIC_KEY) or app.jwt.jwks-uri (JWKS_URI) must be configured."
            );
        }

        this.staticPublicKey = hasPublicKey ? parsePublicKey(publicKeyValue) : null;
        this.jwksUri = hasJwksUri ? jwksUri.trim() : null;
        this.expectedIssuer = expectedIssuer.trim();
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    }

    public VerifiedClaims parseAndVerify(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("JWT token must not be blank.");
        }

        Locator<Key> keyLocator = header -> resolveVerificationKey(header);

        Claims claims = Jwts.parser()
            .keyLocator(keyLocator)
            .requireIssuer(expectedIssuer)
            .build()
            .parseSignedClaims(token)
            .getPayload();

        String subject = claims.getSubject();
        String email = claims.get("email", String.class);
        String roleClaim = claims.get("role", String.class);
        String designationClaim = claims.get("designation", String.class);
        String department = claims.get("department", String.class);
        Number passingYearClaim = claims.get("passingYear", Number.class);
        String jti = claims.getId();

        if (subject == null || email == null || roleClaim == null || department == null || jti == null) {
            throw new JwtException("JWT is missing one or more required claims.");
        }

        Role role = Role.valueOf(roleClaim);
        Designation designation = designationClaim != null
            ? Designation.valueOf(designationClaim)
            : defaultDesignationForRole(role);
        Integer passingYear = passingYearClaim != null ? passingYearClaim.intValue() : null;

        return new VerifiedClaims(
            UUID.fromString(subject),
            email,
            role,
            designation,
            department,
            passingYear,
            jti
        );
    }

    private Key resolveVerificationKey(io.jsonwebtoken.Header header) {
        if (header instanceof JwsHeader jwsHeader && !"RS256".equalsIgnoreCase(jwsHeader.getAlgorithm())) {
            throw new JwtException("Unsupported JWT signing algorithm: " + jwsHeader.getAlgorithm());
        }
        if (staticPublicKey != null) {
            return staticPublicKey;
        }
        String kid = header instanceof JwsHeader jwsHeader ? jwsHeader.getKeyId() : null;
        return resolveKeyFromJwks(kid);
    }

    private RSAPublicKey resolveKeyFromJwks(String kid) {
        Instant now = Instant.now();
        boolean cacheExpired = now.isAfter(jwksCacheExpiresAt) || jwksCache.isEmpty();
        boolean unknownKidNeedsRefresh = kid != null
            && !jwksCache.containsKey(kid)
            && now.isAfter(lastJwksRefreshAt.plus(UNKNOWN_KID_REFRESH_COOLDOWN));

        if (cacheExpired || unknownKidNeedsRefresh) {
            refreshJwks();
        }

        if (kid != null) {
            RSAPublicKey matched = jwksCache.get(kid);
            if (matched != null) {
                return matched;
            }
        }
        if (jwksCache.size() == 1 && kid == null) {
            return jwksCache.values().iterator().next();
        }
        throw new JwtException("No matching JWK found for kid: " + kid);
    }

    private synchronized void refreshJwks() {
        Instant now = Instant.now();
        if (!now.isAfter(lastJwksRefreshAt.plus(Duration.ofSeconds(5))) && !jwksCache.isEmpty()) {
            return;
        }
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(jwksUri))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new JwtException("JWKS endpoint returned status " + response.statusCode());
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode keysNode = root.path("keys");
            if (!keysNode.isArray() || keysNode.isEmpty()) {
                throw new JwtException("JWKS response contained no keys.");
            }

            Map<String, RSAPublicKey> nextKeys = new ConcurrentHashMap<>();
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            for (JsonNode jwk : keysNode) {
                if (!"RSA".equals(jwk.path("kty").asString(""))) {
                    continue;
                }
                String keyId = jwk.path("kid").asString("");
                String n = jwk.path("n").asString("");
                String e = jwk.path("e").asString("");
                if (keyId.isEmpty() || n.isEmpty() || e.isEmpty()) {
                    continue;
                }
                BigInteger modulus = new BigInteger(1, Base64.getUrlDecoder().decode(n));
                BigInteger exponent = new BigInteger(1, Base64.getUrlDecoder().decode(e));
                RSAPublicKey pub = (RSAPublicKey) keyFactory.generatePublic(new RSAPublicKeySpec(modulus, exponent));
                nextKeys.put(keyId, pub);
            }

            if (nextKeys.isEmpty()) {
                throw new JwtException("JWKS response contained no usable RSA keys.");
            }

            jwksCache.clear();
            jwksCache.putAll(nextKeys);
            lastJwksRefreshAt = now;
            jwksCacheExpiresAt = now.plus(JWKS_CACHE_TTL);
        } catch (JwtException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Failed to refresh JWKS from {}: {}", jwksUri, ex.getMessage());
            throw new JwtException("Unable to fetch JWKS verification keys.", ex);
        }
    }

    private static RSAPublicKey parsePublicKey(String rawKey) {
        try {
            String normalized = rawKey
                .replace("\\n", "\n")
                .replaceAll("-----BEGIN [^-]+-----", "")
                .replaceAll("-----END [^-]+-----", "")
                .replaceAll("\\s+", "");
            if (normalized.isEmpty()) {
                throw new IllegalArgumentException("Key material is empty.");
            }
            byte[] der = Base64.getDecoder().decode(normalized);
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            return (RSAPublicKey) keyFactory.generatePublic(new X509EncodedKeySpec(der));
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException(
                "Failed to parse app.jwt.public-key as an RSA X.509 PEM or Base64 DER key.",
                ex
            );
        }
    }

    private static Designation defaultDesignationForRole(Role role) {
        return switch (role) {
            case STUDENT -> Designation.REGULAR_STUDENT;
            case STAFF -> Designation.DEPARTMENT_COORDINATOR;
            case ADMIN -> Designation.PLATFORM_ADMIN;
        };
    }
}
