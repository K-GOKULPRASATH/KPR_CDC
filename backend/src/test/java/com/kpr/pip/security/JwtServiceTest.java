package com.kpr.pip.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kpr.pip.entity.Designation;
import com.kpr.pip.entity.Role;
import com.kpr.pip.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link JwtService} covering RS256 signing, verification, JWK Set structure, and fail-fast key validation.
 */
class JwtServiceTest {

    private static final String ISSUER = "kpr-pip-auth";
    private static final long ACCESS_EXPIRATION_MS = 900_000L;

    private static KeyPair primaryKeyPair;
    private static String primaryPrivatePem;
    private static String primaryPublicPem;
    private static KeyPair secondaryKeyPair;
    private static String secondaryPrivatePem;
    private static String secondaryPublicPem;

    @BeforeAll
    static void setUpKeys() throws NoSuchAlgorithmException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);

        primaryKeyPair = generator.generateKeyPair();
        primaryPrivatePem = toPem("PRIVATE KEY", primaryKeyPair.getPrivate().getEncoded());
        primaryPublicPem = toPem("PUBLIC KEY", primaryKeyPair.getPublic().getEncoded());

        secondaryKeyPair = generator.generateKeyPair();
        secondaryPrivatePem = toPem("PRIVATE KEY", secondaryKeyPair.getPrivate().getEncoded());
        secondaryPublicPem = toPem("PUBLIC KEY", secondaryKeyPair.getPublic().getEncoded());
    }

    @Test
    void generateAccessToken_andParseAndVerify_includesAllRequiredClaimsAndHeaderKid() {
        JwtService jwtService = new JwtService(
            primaryPrivatePem,
            primaryPublicPem,
            ACCESS_EXPIRATION_MS,
            false,
            ISSUER
        );

        UUID userId = UUID.randomUUID();
        User user = createUser(userId, "23cb001@kpriet.ac.in", Role.STUDENT, "CSBS");
        user.setPassingYear(2027);

        String token = jwtService.generateAccessToken(user);
        JwtService.JwtClaims parsed = jwtService.parseAndVerify(token);

        assertThat(parsed.userId()).isEqualTo(userId);
        assertThat(parsed.email()).isEqualTo("23cb001@kpriet.ac.in");
        assertThat(parsed.role()).isEqualTo(Role.STUDENT);
        assertThat(parsed.designation()).isEqualTo(Designation.REGULAR_STUDENT);
        assertThat(parsed.department()).isEqualTo("CSBS");
        assertThat(parsed.passingYear()).isEqualTo(2027);
        assertThat(parsed.jti()).isNotBlank();
        assertThat(UUID.fromString(parsed.jti())).isNotNull();
        assertThat(jwtService.getAccessExpirationSeconds()).isEqualTo(900L);

        Jws<Claims> rawJws = Jwts.parser()
            .verifyWith((RSAPublicKey) primaryKeyPair.getPublic())
            .build()
            .parseSignedClaims(token);

        assertThat(rawJws.getHeader().getAlgorithm()).isEqualTo("RS256");
        assertThat(rawJws.getHeader().getKeyId()).isEqualTo(jwtService.getKeyId());
        assertThat(rawJws.getPayload().getIssuer()).isEqualTo(ISSUER);
        assertThat(rawJws.getPayload().getSubject()).isEqualTo(userId.toString());
        assertThat(rawJws.getPayload().getExpiration()).isAfter(rawJws.getPayload().getIssuedAt());
    }

    @Test
    void parseAndVerify_rejectsTamperedToken() {
        JwtService jwtService = new JwtService(
            primaryPrivatePem,
            primaryPublicPem,
            ACCESS_EXPIRATION_MS,
            false,
            ISSUER
        );
        String token = jwtService.generateAccessToken(createUser(UUID.randomUUID(), "alice@kpr.edu", Role.STAFF, "IT"));

        String[] parts = token.split("\\.");
        assertThat(parts).hasSize(3);
        char firstSigChar = parts[2].charAt(0);
        char mutatedChar = firstSigChar == 'A' ? 'B' : 'A';
        String tampered = parts[0] + "." + parts[1] + "." + mutatedChar + parts[2].substring(1);

        assertThatThrownBy(() -> jwtService.parseAndVerify(tampered))
            .isInstanceOf(JwtException.class);
    }

    @Test
    void parseAndVerify_rejectsTokenSignedWithDifferentKey() {
        JwtService primaryService = new JwtService(
            primaryPrivatePem,
            primaryPublicPem,
            ACCESS_EXPIRATION_MS,
            false,
            ISSUER
        );
        JwtService secondaryService = new JwtService(
            secondaryPrivatePem,
            secondaryPublicPem,
            ACCESS_EXPIRATION_MS,
            false,
            ISSUER
        );

        String foreignToken = secondaryService.generateAccessToken(
            createUser(UUID.randomUUID(), "bob@kpr.edu", Role.STUDENT, "ECE")
        );

        assertThatThrownBy(() -> primaryService.parseAndVerify(foreignToken))
            .isInstanceOf(JwtException.class);
    }

    @Test
    void parseAndVerify_rejectsTokenWithUnexpectedIssuer() {
        JwtService primaryService = new JwtService(
            primaryPrivatePem,
            primaryPublicPem,
            ACCESS_EXPIRATION_MS,
            false,
            ISSUER
        );
        JwtService otherIssuerService = new JwtService(
            primaryPrivatePem,
            primaryPublicPem,
            ACCESS_EXPIRATION_MS,
            false,
            "untrusted-issuer"
        );

        String token = otherIssuerService.generateAccessToken(
            createUser(UUID.randomUUID(), "carol@kpr.edu", Role.STUDENT, "CSE")
        );

        assertThatThrownBy(() -> primaryService.parseAndVerify(token))
            .isInstanceOf(JwtException.class);
    }

    @Test
    void parseAndVerify_rejectsExpiredToken() {
        JwtService jwtService = new JwtService(
            primaryPrivatePem,
            primaryPublicPem,
            ACCESS_EXPIRATION_MS,
            false,
            ISSUER
        );

        Instant now = Instant.now();
        String expiredToken = Jwts.builder()
            .header().keyId(jwtService.getKeyId()).and()
            .issuer(ISSUER)
            .subject(UUID.randomUUID().toString())
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(now.minusSeconds(120)))
            .expiration(Date.from(now.minusSeconds(10)))
            .claim("email", "expired@kpr.edu")
            .claim("role", Role.STUDENT.name())
            .claim("department", "CSE")
            .signWith(primaryKeyPair.getPrivate(), Jwts.SIG.RS256)
            .compact();

        assertThatThrownBy(() -> jwtService.parseAndVerify(expiredToken))
            .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void parseAndVerify_rejectsBlankOrNullToken() {
        JwtService jwtService = new JwtService(
            primaryPrivatePem,
            primaryPublicPem,
            ACCESS_EXPIRATION_MS,
            false,
            ISSUER
        );

        assertThatThrownBy(() -> jwtService.parseAndVerify("   "))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> jwtService.parseAndVerify(null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void getJwkSet_returnsValidPublicRsaJwkWithoutPrivateParameters() {
        JwtService jwtService = new JwtService(
            primaryPrivatePem,
            primaryPublicPem,
            ACCESS_EXPIRATION_MS,
            false,
            ISSUER
        );

        Map<String, Object> jwkSet = jwtService.getJwkSet();
        assertThat(jwkSet).containsKey("keys");

        List<Map<String, Object>> keys = (List<Map<String, Object>>) jwkSet.get("keys");
        assertThat(keys).hasSize(1);

        Map<String, Object> jwk = keys.get(0);
        assertThat(jwk)
            .containsEntry("kty", "RSA")
            .containsEntry("use", "sig")
            .containsEntry("alg", "RS256")
            .containsEntry("kid", jwtService.getKeyId())
            .containsKeys("n", "e")
            .doesNotContainKeys("d", "p", "q", "dp", "dq", "qi");

        RSAPublicKey rsaPublicKey = (RSAPublicKey) primaryKeyPair.getPublic();
        String nEncoded = (String) jwk.get("n");
        String eEncoded = (String) jwk.get("e");
        assertThat(nEncoded).doesNotContain("=");
        assertThat(eEncoded).doesNotContain("=");

        BigInteger decodedModulus = new BigInteger(1, Base64.getUrlDecoder().decode(nEncoded));
        BigInteger decodedExponent = new BigInteger(1, Base64.getUrlDecoder().decode(eEncoded));
        assertThat(decodedModulus).isEqualTo(rsaPublicKey.getModulus());
        assertThat(decodedExponent).isEqualTo(rsaPublicKey.getPublicExponent());
    }

    @Test
    void constructor_whenAllowEphemeralFalseAndKeysMissing_failsFast() {
        assertThatThrownBy(() -> new JwtService("", "", ACCESS_EXPIRATION_MS, false, ISSUER))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("allow-ephemeral-keypair is false");
    }

    @Test
    void constructor_whenOnlyOneKeyConfigured_failsFast() {
        assertThatThrownBy(() -> new JwtService(primaryPrivatePem, "", ACCESS_EXPIRATION_MS, true, ISSUER))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("must be configured together");
    }

    @Test
    void constructor_whenAllowEphemeralTrueAndKeysMissing_generatesUsableKeypair() {
        JwtService jwtService = new JwtService("", "", ACCESS_EXPIRATION_MS, true, ISSUER);
        User user = createUser(UUID.randomUUID(), "ephemeral@kpr.edu", Role.ADMIN, "Placement");

        String token = jwtService.generateAccessToken(user);
        JwtService.JwtClaims claims = jwtService.parseAndVerify(token);

        assertThat(claims.userId()).isEqualTo(user.getId());
        assertThat(claims.role()).isEqualTo(Role.ADMIN);
        assertThat(jwtService.getJwkSet()).containsKey("keys");
    }

    private static User createUser(UUID id, String email, Role role, String department) {
        User user = new User();
        user.setId(id);
        user.setName("Test User");
        user.setEmail(email);
        user.setPasswordHash("hashed");
        user.setRole(role);
        user.setDepartment(department);
        user.setActive(true);
        return user;
    }

    private static String toPem(String type, byte[] encoded) {
        String base64 = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(encoded);
        return "-----BEGIN " + type + "-----\n" + base64 + "\n-----END " + type + "-----";
    }
}
