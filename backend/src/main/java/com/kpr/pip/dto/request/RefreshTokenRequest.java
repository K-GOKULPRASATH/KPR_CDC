package com.kpr.pip.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for rotating a refresh token and obtaining a new access token pair.
 */
public record RefreshTokenRequest(
    @NotBlank(message = "Refresh token is required")
    String refreshToken
) {
}
