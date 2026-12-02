package com.kpr.pip.aptitude.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kpr.pip.aptitude.entity.Designation;
import com.kpr.pip.aptitude.entity.Role;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class JwtVerificationServiceTest {

    private static final String ISSUER = "kpr-pip-auth";
    private static KeyPair primaryKeyPair;
    private static String primaryPublicPem;
    private static KeyPair secondaryKeyPair;
    private static ObjectMapper objectMapper;

    @BeforeAll
    static void setUp() throws NoSuchAlgorithmException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        primaryKeyPair = generator.generateKeyPair();
        primaryPublicPem = toPem("PUBLIC KEY", primaryKeyPair.getPublic().getEncoded());
        secondaryKeyPair = generator.generateKeyPair();
        objectMapper = JsonMapper.builder().build();
    }

    @Test
    void parseAndVerify_validRs256Token_extractsClaimsIncludingDesignationAndPassingYear() {
        JwtVerificationService service = new JwtVerificationService(primaryPublicPem, "", ISSUER, objectMapper);
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();

        String token = Jwts.builder()
            .header().keyId("test-kid").and()
            .issuer(ISSUER)
            .subject(userId.toString())
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(900)))
            .claim("email", "23cb001@kpriet.ac.in")
            .claim("role", Role.STUDENT.name())
            .claim("designation", Designation.REGULAR_STUDENT.name())
            .claim("department", "CSBS")
            .claim("passingYear", 2027)
            .signWith(primaryKeyPair.getPrivate(), Jwts.SIG.RS256)
            .compact();

        JwtVerificationService.VerifiedClaims claims = service.parseAndVerify(token);

        assertThat(claims.userId()).isEqualTo(userId);
        assertThat(claims.email()).isEqualTo("23cb001@kpriet.ac.in");
        assertThat(claims.role()).isEqualTo(Role.STUDENT);
        assertThat(claims.designation()).isEqualTo(Designation.REGULAR_STUDENT);
        assertThat(claims.department()).isEqualTo("CSBS");
        assertThat(claims.passingYear()).isEqualTo(2027);
    }

    @Test
    void parseAndVerify_rejectsTamperedExpiredWrongKeyWrongIssuerAndSymmetricTokens() {
        JwtVerificationService service = new JwtVerificationService(primaryPublicPem, "", ISSUER, objectMapper);
        Instant now = Instant.now();

        String expired = Jwts.builder()
            .issuer(ISSUER)
            .subject(UUID.randomUUID().toString())
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(now.minusSeconds(120)))
            .expiration(Date.from(now.minusSeconds(10)))
            .claim("email", "23cb001@kpriet.ac.in")
            .claim("role", "STUDENT")
            .claim("department", "CSBS")
            .signWith(primaryKeyPair.getPrivate(), Jwts.SIG.RS256)
            .compact();
        assertThatThrownBy(() -> service.parseAndVerify(expired)).isInstanceOf(ExpiredJwtException.class);

        String foreign = Jwts.builder()
            .issuer(ISSUER)
            .subject(UUID.randomUUID().toString())
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(300)))
            .claim("email", "23cb001@kpriet.ac.in")
            .claim("role", "STUDENT")
            .claim("department", "CSBS")
            .signWith(secondaryKeyPair.getPrivate(), Jwts.SIG.RS256)
            .compact();
        assertThatThrownBy(() -> service.parseAndVerify(foreign)).isInstanceOf(JwtException.class);

        String wrongIssuer = Jwts.builder()
            .issuer("evil-issuer")
            .subject(UUID.randomUUID().toString())
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(300)))
            .claim("email", "23cb001@kpriet.ac.in")
            .claim("role", "STUDENT")
            .claim("department", "CSBS")
            .signWith(primaryKeyPair.getPrivate(), Jwts.SIG.RS256)
            .compact();
        assertThatThrownBy(() -> service.parseAndVerify(wrongIssuer)).isInstanceOf(JwtException.class);

        String hs256 = Jwts.builder()
            .issuer(ISSUER)
            .subject(UUID.randomUUID().toString())
            .id(UUID.randomUUID().toString())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(300)))
            .claim("email", "23cb001@kpriet.ac.in")
            .claim("role", "ADMIN")
            .claim("department", "Administration")
            .signWith(Keys.hmacShaKeyFor("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8)))
            .compact();
        assertThatThrownBy(() -> service.parseAndVerify(hs256)).isInstanceOf(JwtException.class);
    }

    @Test
    void constructor_failsFastWhenBothPublicKeyAndJwksMissing() {
        assertThatThrownBy(() -> new JwtVerificationService("", "", ISSUER, objectMapper))
            .isInstanceOf(IllegalStateException.class);
    }

    private static String toPem(String type, byte[] encoded) {
        String base64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8)).encodeToString(encoded);
        return "-----BEGIN " + type + "-----\n" + base64 + "\n-----END " + type + "-----";
    }
}
