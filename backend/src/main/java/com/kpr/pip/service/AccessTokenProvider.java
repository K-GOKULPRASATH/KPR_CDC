package com.kpr.pip.service;

import com.kpr.pip.entity.User;

/**
 * Abstraction for generating short-lived JWT access tokens, decoupling auth services
 * from the cryptographic JWT implementation in the security layer.
 */
public interface AccessTokenProvider {

    String generateAccessToken(User user);

    long getAccessExpirationSeconds();
}
