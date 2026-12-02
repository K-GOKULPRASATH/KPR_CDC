package com.kpr.pip.security;

import com.kpr.pip.entity.Designation;
import com.kpr.pip.entity.Role;
import com.kpr.pip.entity.User;
import com.kpr.pip.service.AccessTokenProvider;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * RS256 JWT signing, verification, and JWK Set publisher implementing {@link AccessTokenProvider}.
 */
@Service
public class JwtService implements AccessTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private static final int RSA_KEY_SIZE_BITS = 2048;

    /**
     * Verified identity claims extracted from an RS256 access token.
     */
    public record JwtClaims(
        UUID userId,
        String email,
        Role role,
        Designation designation,
        String department,
        Integer passingYear,
        String jti
    ) {
    }

    private final RSAPrivateKey privateKey;
    private final RSAPublicKey publicKey;
    private final String keyId;
    private final String issuer;
    private final long accessExpirationMs;
    private final JwtParser jwtParser;
    private final Map<String, Object> jwkSet;

    public JwtService(
        @Value("${app.jwt.private-key:}") String privateKeyValue,
        @Value("${app.jwt.public-key:}") String publicKeyValue,
        @Value("${app.jwt.access-expiration-ms:900000}") long accessExpirationMs,
        @Value("${app.jwt.allow-ephemeral-keypair:true}") boolean allowEphemeralKeypair,
        @Value("${app.jwt.issuer:kpr-pip-auth}") String issuer
    ) {
        if (accessExpirationMs <= 0) {
            throw new IllegalArgumentException("app.jwt.access-expiration-ms must be positive.");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("app.jwt.issuer must not be blank.");
        }

        this.accessExpirationMs = accessExpirationMs;
        this.issuer = issuer.trim();

        boolean hasPrivate = privateKeyValue != null && !privateKeyValue.isBlank();
        boolean hasPublic = publicKeyValue != null && !publicKeyValue.isBlank();

        if (hasPrivate != hasPublic) {
            throw new IllegalStateException(
                "Both app.jwt.private-key and app.jwt.public-key must be configured together."
            );
        }

        if (!hasPrivate) {
            if (!allowEphemeralKeypair) {
                throw new IllegalStateException(
                    "RSA JWT keys (app.jwt.private-key / app.jwt.public-key) are required when "
                        + "app.jwt.allow-ephemeral-keypair is false."
                );
            }
            KeyPair ephemeral = generateEphemeralKeyPair();
            this.privateKey = (RSAPrivateKey) ephemeral.getPrivate();
            this.publicKey = (RSAPublicKey) ephemeral.getPublic();
            log.warn(
                "JWT RSA keys are not configured; generated an ephemeral 2048-bit RSA keypair for this process. "
                    + "Tokens will become invalid on restart. Configure JWT_PRIVATE_KEY and JWT_PUBLIC_KEY in production."
            );
        } else {
            this.privateKey = parsePrivateKey(privateKeyValue);
            this.publicKey = parsePublicKey(publicKeyValue);
        }

        this.keyId = computeKeyId(this.publicKey);
        this.jwtParser = Jwts.parser()
            .verifyWith(this.publicKey)
            .requireIssuer(this.issuer)
            .build();
        this.jwkSet = buildJwkSet(this.publicKey, this.keyId);
    }

    @Override
    public String generateAccessToken(User user) {
        Objects.requireNonNull(user, "user must not be null");
        Objects.requireNonNull(user.getId(), "user.id must not be null");
        Objects.requireNonNull(user.getRole(), "user.role must not be null");

        Instant now = Instant.now();
        Instant expiry = now.plusMillis(accessExpirationMs);

        Designation designation = user.getDesignation() != null
            ? user.getDesignation()
            : defaultDesignationForRole(user.getRole());

        var builder = Jwts.builder()
            .header()
                .keyId(keyId)
                .and()
            .issuer(issuer)
            .subject(user.getId().toString())
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiry))
            .claim("email", user.getEmail())
            .claim("role", user.getRole().name())
            .claim("designation", designation.name())
            .claim("department", user.getDepartment());

        if (user.getPassingYear() != null) {
            builder.claim("passingYear", user.getPassingYear());
        }

        return builder
            .signWith(privateKey, Jwts.SIG.RS256)
            .compact();
    }

    @Override
    public long getAccessExpirationSeconds() {
        return Math.max(1L, accessExpirationMs / 1000L);
    }

    public JwtClaims parseAndVerify(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("JWT token must not be blank.");
        }

        Claims claims = jwtParser.parseSignedClaims(token).getPayload();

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

        return new JwtClaims(
            UUID.fromString(subject),
            email,
            role,
            designation,
            department,
            passingYear,
            jti
        );
    }

    private static Designation defaultDesignationForRole(Role role) {
        return switch (role) {
            case STUDENT -> Designation.REGULAR_STUDENT;
            case STAFF -> Designation.DEPARTMENT_COORDINATOR;
            case ADMIN -> Designation.PLATFORM_ADMIN;
        };
    }

    public Map<String, Object> getJwkSet() {
        return jwkSet;
    }

    public String getKeyId() {
        return keyId;
    }

    private static KeyPair generateEphemeralKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(RSA_KEY_SIZE_BITS);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("RSA algorithm is unavailable in the JVM.", ex);
        }
    }

    private static RSAPrivateKey parsePrivateKey(String rawKey) {
        try {
            byte[] der = decodeKeyBytes(rawKey);
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            return (RSAPrivateKey) keyFactory.generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException(
                "Failed to parse app.jwt.private-key as an RSA PKCS#8 PEM or Base64 DER key.",
                ex
            );
        }
    }

    private static RSAPublicKey parsePublicKey(String rawKey) {
        try {
            byte[] der = decodeKeyBytes(rawKey);
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            return (RSAPublicKey) keyFactory.generatePublic(new X509EncodedKeySpec(der));
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException(
                "Failed to parse app.jwt.public-key as an RSA X.509 PEM or Base64 DER key.",
                ex
            );
        }
    }

    private static byte[] decodeKeyBytes(String rawKey) {
        String normalized = rawKey
            .replace("\\n", "\n")
            .replaceAll("-----BEGIN [^-]+-----", "")
            .replaceAll("-----END [^-]+-----", "")
            .replaceAll("\\s+", "");
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Key material is empty.");
        }
        return Base64.getDecoder().decode(normalized);
    }

    private static String computeKeyId(RSAPublicKey publicKey) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(publicKey.getEncoded());
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable in the JVM.", ex);
        }
    }

    private static Map<String, Object> buildJwkSet(RSAPublicKey publicKey, String keyId) {
        Map<String, Object> jwk = new LinkedHashMap<>();
        jwk.put("kty", "RSA");
        jwk.put("use", "sig");
        jwk.put("alg", "RS256");
        jwk.put("kid", keyId);
        jwk.put("n", encodeUnsignedBigInt(publicKey.getModulus()));
        jwk.put("e", encodeUnsignedBigInt(publicKey.getPublicExponent()));
        return Map.of("keys", List.of(Map.copyOf(jwk)));
    }

    private static String encodeUnsignedBigInt(BigInteger value) {
        byte[] signed = value.toByteArray();
        // BigInteger prepends a 0x00 sign byte when the MSB is set; JWK requires unsigned big-endian bytes.
        byte[] unsigned = (signed.length > 1 && signed[0] == 0)
            ? Arrays.copyOfRange(signed, 1, signed.length)
            : signed;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(unsigned);
    }
}
