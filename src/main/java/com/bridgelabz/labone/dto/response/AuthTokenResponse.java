package com.bridgelabz.labone.dto.response;

import java.time.Instant;

/**
 * Response payload containing the signed LabOne bearer JWT and its UTC expiration timestamp.
 */
public record AuthTokenResponse(
        String token,
        Instant expiresAt
) {
}
