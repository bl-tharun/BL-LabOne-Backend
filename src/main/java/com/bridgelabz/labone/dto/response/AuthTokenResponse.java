package com.bridgelabz.labone.dto.response;

import java.time.Instant;

/**
 * Response payload with the signed LabOne bearer JWT, the refresh token that renews it, and their UTC expiry times.
 */
public record AuthTokenResponse(
        String token,
        Instant expiresAt,
        String refreshToken,
        Instant refreshExpiresAt
) {
}
