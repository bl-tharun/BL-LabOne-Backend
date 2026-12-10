package com.bridgelabz.labone.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Externalized authentication properties for Google ID token verification and LabOne bearer JWT issuance.
 */
@ConfigurationProperties(prefix = "app.security")
public record AuthProperties(Google google, Jwt jwt) {

    public record Google(
            String clientId,
            String hostedDomain,
            String jwkSetUri
    ) {
    }

    public record Jwt(
            String secret,
            Duration expiration,
            Duration refreshExpiration
    ) {
    }
}
