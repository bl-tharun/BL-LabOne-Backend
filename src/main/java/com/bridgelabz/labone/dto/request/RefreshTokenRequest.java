package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload carrying a refresh token, for POST /auth/refresh and POST /auth/logout.
 */
public record RefreshTokenRequest(
        @NotBlank(message = "refreshToken is required")
        String refreshToken
) {
}
