package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.DevSignInRequest;
import com.bridgelabz.labone.dto.response.AuthTokenResponse;
import com.bridgelabz.labone.security.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test sign-in for frontend and QA: signs in as a test user without Google when the shared secret matches (D-49).
 * Never registered in prod; answers 401 everywhere else unless DEV_SIGN_IN_SECRET is set.
 */
@RestController
@Profile("!prod")
@Tag(name = "Authentication", description = "Google ID token authentication, JWT refresh, and caller profile")
public class DevSignInController {

    private static final Logger log = LoggerFactory.getLogger(DevSignInController.class);
    private static final String GENERIC_ACCESS_DENIED = "You don't have access to LabOne";
    private static final int MIN_SECRET_BYTES = 32;

    private final AuthService authService;
    private final byte[] secret;
    private final String emailSuffix;

    public DevSignInController(
            AuthService authService,
            @Value("${app.security.dev-sign-in.secret:}") String secret,
            @Value("${app.security.dev-sign-in.email-domain:example.test}") String emailDomain) {
        this.authService = authService;
        String trimmed = secret == null ? "" : secret.strip();
        if (!trimmed.isEmpty() && trimmed.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("DEV_SIGN_IN_SECRET must be at least 32 bytes");
        }
        if (!trimmed.isEmpty() && (emailDomain == null || emailDomain.isBlank())) {
            throw new IllegalStateException("DEV_SIGN_IN_EMAIL_DOMAIN must be set when DEV_SIGN_IN_SECRET is");
        }
        this.secret = trimmed.isEmpty() ? null : trimmed.getBytes(StandardCharsets.UTF_8);
        this.emailSuffix = emailDomain == null ? "" : "@" + emailDomain.strip().toLowerCase(Locale.ROOT);
        if (this.secret != null) {
            log.warn("Test sign-in is enabled for {} accounts", this.emailSuffix);
        }
    }

    @PostMapping(AppConstants.DEV_SIGN_IN_API)
    @Operation(summary = "Sign in as a test user (not in prod)",
            description = "For frontend and QA: returns the same tokens as Google sign-in for an active test user "
                    + "whose email is in the test domain. Needs the shared secret in the "
                    + AppConstants.DEV_SIGN_IN_SECRET_HEADER + " header; any failure is a 401.")
    public AuthTokenResponse signIn(
            @Parameter(description = "Shared test sign-in secret")
            @RequestHeader(name = AppConstants.DEV_SIGN_IN_SECRET_HEADER, required = false) String providedSecret,
            @Valid @RequestBody DevSignInRequest request) {
        // MessageDigest.isEqual compares in constant time, so the secret can't be guessed byte by byte.
        if (secret == null || providedSecret == null
                || !MessageDigest.isEqual(secret, providedSecret.strip().getBytes(StandardCharsets.UTF_8))) {
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }
        if (!request.email().strip().toLowerCase(Locale.ROOT).endsWith(emailSuffix)) {
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }
        return authService.devSignIn(request.email());
    }
}
