package com.kpr.pip.compiler.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kpr.pip.compiler.entity.Designation;
import com.kpr.pip.compiler.entity.Role;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class JwtVerificationServiceTest {

    @Test
    void parsesValidRs256TokenWithAllClaims() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        KeyPair keyPair = gen.generateKeyPair();
        String base64PublicKey = Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded());

        JwtVerificationService service = new JwtVerificationService(
            base64PublicKey,
            "",
            "kpr-pip-auth",
            new ObjectMapper()
        );

        UUID userId = UUID.randomUUID();
        String token = Jwts.builder()
            .issuer("kpr-pip-auth")
            .subject(userId.toString())
            .id(UUID.randomUUID().toString())
            .claim("email", "23cs001@kpriet.ac.in")
            .claim("role", "STUDENT")
            .claim("designation", "REGULAR_STUDENT")
            .claim("department", "CSE")
            .claim("passingYear", 2027)
            .issuedAt(Date.from(Instant.now()))
            .expiration(Date.from(Instant.now().plusSeconds(300)))
            .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
            .compact();

        JwtVerificationService.VerifiedClaims verified = service.parseAndVerify(token);

        assertThat(verified.userId()).isEqualTo(userId);
        assertThat(verified.email()).isEqualTo("23cs001@kpriet.ac.in");
        assertThat(verified.role()).isEqualTo(Role.STUDENT);
        assertThat(verified.designation()).isEqualTo(Designation.REGULAR_STUDENT);
        assertThat(verified.department()).isEqualTo("CSE");
        assertThat(verified.passingYear()).isEqualTo(2027);
    }

    @Test
    void rejectsTokenSignedWithDifferentKey() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        KeyPair trustedPair = gen.generateKeyPair();
        KeyPair untrustedPair = gen.generateKeyPair();

        JwtVerificationService service = new JwtVerificationService(
            Base64.getEncoder().encodeToString(trustedPair.getPublic().getEncoded()),
            "",
            "kpr-pip-auth",
            new ObjectMapper()
        );

        String forgedToken = Jwts.builder()
            .issuer("kpr-pip-auth")
            .subject(UUID.randomUUID().toString())
            .id(UUID.randomUUID().toString())
            .claim("email", "admin@kpriet.ac.in")
            .claim("role", "ADMIN")
            .claim("department", "ALL")
            .expiration(Date.from(Instant.now().plusSeconds(300)))
            .signWith(untrustedPair.getPrivate(), Jwts.SIG.RS256)
            .compact();

        assertThatThrownBy(() -> service.parseAndVerify(forgedToken))
            .isInstanceOf(JwtException.class);
    }

    @Test
    void requiresPublicKeyOrJwksUri() {
        assertThatThrownBy(() -> new JwtVerificationService("", "", "kpr-pip-auth", new ObjectMapper()))
            .isInstanceOf(IllegalStateException.class);
    }
}
