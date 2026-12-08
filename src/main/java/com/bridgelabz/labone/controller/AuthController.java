package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.GoogleAuthRequest;
import com.bridgelabz.labone.dto.response.AuthTokenResponse;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.security.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exposes Google ID token exchange, silent JWT refresh, and current user profile/scope endpoints (§6, AUTH-01/02/03).
 */
@RestController
@Tag(name = "Authentication", description = "Google ID token authentication, JWT refresh, and caller profile")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping(AppConstants.AUTH_API + "/google")
    @Operation(summary = "Sign in with Google ID token",
            description = "Verifies a Google Identity Services ID token and returns an 8-hour LabOne bearer JWT.")
    public AuthTokenResponse authenticateGoogle(@Valid @RequestBody GoogleAuthRequest request) {
        return authService.authenticateWithGoogle(request.idToken());
    }

    @PostMapping(AppConstants.AUTH_API + "/refresh")
    @Operation(summary = "Refresh LabOne bearer JWT",
            description = "Issues a fresh 8-hour LabOne bearer JWT for an active authenticated user.")
    public AuthTokenResponse refresh(@AuthenticationPrincipal MeResponse principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return authService.refreshToken(principal);
    }

    @GetMapping(AppConstants.ME_API)
    @Operation(summary = "Get current authenticated user",
            description = "Returns the provisioned user's id, designation, per-request §2 scope, and home page.")
    public MeResponse me(@AuthenticationPrincipal MeResponse principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return principal;
    }
}
