package com.kpr.pip.dto.response;

import com.kpr.pip.entity.User;
import java.util.Objects;

/**
 * Authentication response containing issued Bearer access token, opaque refresh token, expiry, and user summary.
 */
public record AuthResponse(
    String accessToken,
    String refreshToken,
    String tokenType,
    long expiresIn,
    UserResponse user
) {

    private static final String BEARER_TOKEN_TYPE = "Bearer";

    /**
     * Builds a standard Bearer {@link AuthResponse} from issued tokens and the authenticated {@link User}.
     */
    public static AuthResponse bearer(
        String accessToken,
        String refreshToken,
        long expiresInSeconds,
        User user
    ) {
        Objects.requireNonNull(user, "user must not be null");
        return new AuthResponse(
            accessToken,
            refreshToken,
            BEARER_TOKEN_TYPE,
            expiresInSeconds,
            UserResponse.from(user)
        );
    }
}
