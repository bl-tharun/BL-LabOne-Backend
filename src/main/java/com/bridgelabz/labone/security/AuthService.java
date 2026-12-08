package com.bridgelabz.labone.security;

import com.bridgelabz.labone.dto.response.AuthTokenResponse;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.service.AppUserService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;

/**
 * Verifies Google Identity Services ID tokens and issues/refreshes short-lived HS256 LabOne JWTs (§6, AUTH-01/02).
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Set<String> GOOGLE_ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");
    private static final String GENERIC_ACCESS_DENIED = "You don't have access to LabOne";

    private final AppUserService appUserService;
    private final JwtEncoder appJwtEncoder;
    private final AuthProperties authProperties;
    private final Clock clock;
    // Kept private (not a Spring bean) so it never clashes with the resource server's HS256 JwtDecoder.
    private final JwtDecoder googleIdTokenDecoder;

    @Autowired
    public AuthService(
            AppUserService appUserService,
            JwtEncoder appJwtEncoder,
            AuthProperties authProperties,
            Clock clock) {
        this(appUserService, appJwtEncoder, authProperties, clock, buildGoogleDecoder(authProperties));
    }

    AuthService(
            AppUserService appUserService,
            JwtEncoder appJwtEncoder,
            AuthProperties authProperties,
            Clock clock,
            JwtDecoder googleIdTokenDecoder) {
        this.appUserService = appUserService;
        this.appJwtEncoder = appJwtEncoder;
        this.authProperties = authProperties;
        this.clock = clock;
        this.googleIdTokenDecoder = googleIdTokenDecoder;
    }

    /**
     * Verifies a Google ID token, enforces hosted domain & active provisioning, and mints an 8-hour LabOne JWT.
     */
    public AuthTokenResponse authenticateWithGoogle(String idToken) {
        if (idToken == null || idToken.isBlank()) {
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }

        Jwt googleJwt;
        try {
            googleJwt = googleIdTokenDecoder.decode(idToken);
        } catch (JwtException ex) {
            log.warn("Google ID token verification failed: {}", ex.getMessage());
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED, ex);
        }

        if (!Boolean.TRUE.equals(googleJwt.getClaimAsBoolean("email_verified"))) {
            log.warn("Google sign-in rejected: email_verified is not true");
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }

        String hostedDomain = authProperties.google().hostedDomain();
        String hdClaim = googleJwt.getClaimAsString("hd");
        if (hostedDomain != null && !hostedDomain.isBlank()
                && (hdClaim == null || !hostedDomain.equalsIgnoreCase(hdClaim.trim()))) {
            log.warn("Google sign-in rejected: hosted domain mismatch hd={}", hdClaim);
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }

        MeResponse userProfile = appUserService.authenticateGoogleUser(
                googleJwt.getClaimAsString("email"),
                googleJwt.getSubject()
        );
        return issueToken(userProfile.id());
    }

    /**
     * Re-issues a fresh 8-hour LabOne JWT for an already-authenticated active user (AUTH-02).
     */
    public AuthTokenResponse refreshToken(MeResponse userProfile) {
        if (userProfile == null || userProfile.id() == null || userProfile.id().isBlank()) {
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }
        return issueToken(userProfile.id());
    }

    private AuthTokenResponse issueToken(String userId) {
        Instant now = Instant.now(clock);
        Instant expiresAt = now.plus(authProperties.jwt().expiration());
        // Keep only sub, iat, and exp in the app token — no PII (email/name) inside the JWT payload.
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(userId)
                .issuedAt(now)
                .expiresAt(expiresAt)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String tokenValue = appJwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AuthTokenResponse(tokenValue, expiresAt);
    }

    private static JwtDecoder buildGoogleDecoder(AuthProperties authProperties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(authProperties.google().jwkSetUri())
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(googleTokenValidator(authProperties.google().clientId()));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> googleTokenValidator(String expectedClientId) {
        // Read iss as a string instead of jwt.getIssuer(): bare "accounts.google.com" has no URL scheme.
        OAuth2TokenValidator<Jwt> issuerValidator = jwt -> {
            String issuer = jwt.getClaimAsString(JwtClaimNames.ISS);
            return issuer != null && GOOGLE_ISSUERS.contains(issuer)
                    ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(
                            new OAuth2Error("invalid_token", "Unexpected issuer", null));
        };
        return new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                issuerValidator,
                audienceValidator(expectedClientId)
        );
    }

    private static OAuth2TokenValidator<Jwt> audienceValidator(String expectedClientId) {
        return jwt -> {
            List<String> audience = jwt.getAudience();
            if (expectedClientId != null && !expectedClientId.isBlank()
                    && audience != null && audience.contains(expectedClientId)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "Google ID token audience mismatch", null));
        };
    }
}
