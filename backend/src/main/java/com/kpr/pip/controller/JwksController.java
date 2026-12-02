package com.kpr.pip.controller;

import com.kpr.pip.security.JwtService;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes the public RSA JSON Web Key Set (JWKS) for RS256 access token verification by downstream services.
 */
@RestController
public class JwksController {

    private final JwtService jwtService;

    public JwksController(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @GetMapping(path = "/.well-known/jwks.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> getJwkSet() {
        return ResponseEntity.ok(jwtService.getJwkSet());
    }
}
