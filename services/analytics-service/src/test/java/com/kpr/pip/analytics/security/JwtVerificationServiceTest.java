package com.kpr.pip.analytics.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.kpr.pip.analytics.entity.Designation;
import com.kpr.pip.analytics.entity.Role;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class JwtVerificationServiceTest {

    private static KeyPair keyPair;
    private static KeyPair otherKeyPair;
    private static JwtVerificationService verificationService;

    @BeforeAll
    static void setUp() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
        otherKeyPair = generator.generateKeyPair();

        String pubBase64 = Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded());
        verificationService = new JwtVerificationService(pubBase64, "", "kpr-pip-auth", new ObjectMapper());
    }

    @Test
    void verifiesValidRs256TokenAndExtractsClaims() {
        UUID userId = UUID.randomUUID();
        String token = Jwts.builder()
            .issuer("kpr-pip-auth")
            .subject(userId.toString())
            .id(UUID.randomUUID().toString())
            .claim("email", "23cb001@kpriet.ac.in")
            .claim("role", Role.STUDENT.name())
            .claim("designation", Designation.REGULAR_STUDENT.name())
            .claim("department", "CSBS")
            .claim("passingYear", 2027)
            .issuedAt(Date.from(Instant.now()))
            .expiration(Date.from(Instant.now().plusSeconds(600)))
            .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
            .compact();

        JwtVerificationService.VerifiedClaims claims = verificationService.parseAndVerify(token);
        assertEquals(userId, claims.userId());
        assertEquals("23cb001@kpriet.ac.in", claims.email());
        assertEquals(Role.STUDENT, claims.role());
        assertEquals(Designation.REGULAR_STUDENT, claims.designation());
        assertEquals("CSBS", claims.department());
        assertEquals(2027, claims.passingYear());
    }

    @Test
    void rejectsTokenSignedByUnknownKey() {
        String token = Jwts.builder()
            .issuer("kpr-pip-auth")
            .subject(UUID.randomUUID().toString())
            .id(UUID.randomUUID().toString())
            .claim("email", "attacker@kpriet.ac.in")
            .claim("role", Role.ADMIN.name())
            .claim("designation", Designation.PLATFORM_ADMIN.name())
            .claim("department", "ALL")
            .issuedAt(Date.from(Instant.now()))
            .expiration(Date.from(Instant.now().plusSeconds(600)))
            .signWith(otherKeyPair.getPrivate(), Jwts.SIG.RS256)
            .compact();

        assertThrows(JwtException.class, () -> verificationService.parseAndVerify(token));
    }
}
