package com.bridgelabz.labone.security;

import com.bridgelabz.labone.dto.response.AuthTokenResponse;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.entity.RefreshToken;
import com.bridgelabz.labone.repository.RefreshTokenRepository;
import com.bridgelabz.labone.service.AppUserService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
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
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifies Google Identity Services ID tokens, issues HS256 LabOne JWTs with rotating refresh tokens, and revokes
 * refresh tokens on logout (§6, AUTH-01/02).
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Set<String> GOOGLE_ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");
    private static final String GENERIC_ACCESS_DENIED = "You don't have access to LabOne";
    private static final int REFRESH_TOKEN_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AppUserService appUserService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtEncoder appJwtEncoder;
    private final AuthProperties authProperties;
    private final Clock clock;
    // Kept private (not a Spring bean) so it never clashes with the resource server's HS256 JwtDecoder.
    private final JwtDecoder googleIdTokenDecoder;

    @Autowired
    public AuthService(
            AppUserService appUserService,
            RefreshTokenRepository refreshTokenRepository,
            JwtEncoder appJwtEncoder,
            AuthProperties authProperties,
            Clock clock) {
        this(appUserService, refreshTokenRepository, appJwtEncoder, authProperties, clock,
                buildGoogleDecoder(authProperties));
    }

    AuthService(
            AppUserService appUserService,
            RefreshTokenRepository refreshTokenRepository,
            JwtEncoder appJwtEncoder,
            AuthProperties authProperties,
            Clock clock,
            JwtDecoder googleIdTokenDecoder) {
        this.appUserService = appUserService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.appJwtEncoder = appJwtEncoder;
        this.authProperties = authProperties;
        this.clock = clock;
        this.googleIdTokenDecoder = googleIdTokenDecoder;
    }

    /**
     * Verifies a Google ID token, enforces hosted domain & active provisioning, and mints an 8-hour LabOne JWT
     * plus a refresh token.
     */
    @Transactional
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
        return issueTokens(userProfile.id());
    }

    /** Issues tokens for an active test user without Google; the caller has already checked the secret (D-49). */
    @Transactional
    public AuthTokenResponse devSignIn(String email) {
        return issueTokens(appUserService.devSignIn(email).id());
    }

    /**
     * Exchanges a valid refresh token for a new JWT and a new refresh token; the presented one is revoked (AUTH-02).
     * A refresh token that was already revoked means it leaked or was replayed, so every active one the user has is
     * revoked too.
     */
    @Transactional(noRollbackFor = BadCredentialsException.class)
    public AuthTokenResponse refresh(String refreshTokenValue) {
        Instant now = Instant.now(clock);
        RefreshToken current = findRefreshToken(refreshTokenValue)
                .orElseThrow(() -> new BadCredentialsException(GENERIC_ACCESS_DENIED));

        if (current.isRevoked()) {
            log.warn("Revoked refresh token reused; revoking all refresh tokens for user id={}", current.getUserId());
            refreshTokenRepository.revokeAllActiveForUser(current.getUserId(), now);
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }
        if (!current.getExpiresAt().isAfter(now)) {
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }

        // Throws a 401 for a deactivated or deleted user, so their refresh tokens stop working at once (AUTH-05).
        appUserService.getActiveUserProfile(current.getUserId());

        current.revoke(now);
        log.debug("Rotated refresh token for user id={}", current.getUserId());
        return issueTokens(current.getUserId());
    }

    /**
     * Revokes the given refresh token. Unknown or already revoked tokens are ignored, so logout always succeeds.
     * The JWT itself stays valid until it expires; the client discards it.
     */
    @Transactional
    public void logout(String refreshTokenValue) {
        findRefreshToken(refreshTokenValue).ifPresent(token -> {
            if (!token.isRevoked()) {
                token.revoke(Instant.now(clock));
                log.debug("Revoked refresh token on logout for user id={}", token.getUserId());
            }
        });
    }

    private Optional<RefreshToken> findRefreshToken(String refreshTokenValue) {
        if (refreshTokenValue == null || refreshTokenValue.isBlank()) {
            return Optional.empty();
        }
        return refreshTokenRepository.findByTokenHash(sha256Hex(refreshTokenValue.strip()));
    }

    private AuthTokenResponse issueTokens(String userId) {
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

        byte[] randomBytes = new byte[REFRESH_TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(randomBytes);
        String refreshTokenValue = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        Instant refreshExpiresAt = now.plus(authProperties.jwt().refreshExpiration());
        refreshTokenRepository.save(new RefreshToken(userId, sha256Hex(refreshTokenValue), now, refreshExpiresAt));

        return new AuthTokenResponse(tokenValue, expiresAt, refreshTokenValue, refreshExpiresAt);
    }

    static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }

    private static JwtDecoder buildGoogleDecoder(AuthProperties authProperties) {
        String clientId = authProperties.google().clientId();
        if (clientId == null || clientId.isBlank()) {
            log.warn("GOOGLE_CLIENT_ID is blank; all Google ID token sign-ins will be rejected");
        }
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(authProperties.google().jwkSetUri())
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(googleTokenValidator(clientId));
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
