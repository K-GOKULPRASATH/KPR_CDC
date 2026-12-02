package com.kpr.pip.service;

import com.kpr.pip.entity.RefreshToken;
import com.kpr.pip.entity.User;

/**
 * Service managing opaque refresh token issuance, single-use rotation, reuse detection, and revocation.
 */
public interface RefreshTokenService {

    /**
     * Newly issued refresh token pair containing the raw client token and persisted entity.
     */
    record IssuedRefreshToken(String rawToken, RefreshToken entity) {
    }

    /**
     * Result of a successful refresh token rotation containing the replacement raw token and owning user.
     */
    record RotatedRefreshToken(String rawToken, User user) {
    }

    IssuedRefreshToken issueNewFamily(User user);

    RotatedRefreshToken rotateToken(String rawRefreshToken);

    void revokeToken(String rawRefreshToken);
}
