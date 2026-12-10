package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.GoogleAuthRequest;
import com.bridgelabz.labone.dto.request.RefreshTokenRequest;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exposes Google ID token exchange, refresh-token rotation, logout, and current user profile/scope endpoints
 * (§6, AUTH-01/02/03).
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
            description = "Verifies a Google Identity Services ID token and returns an 8-hour LabOne bearer JWT "
                    + "and a refresh token.")
    public AuthTokenResponse authenticateGoogle(@Valid @RequestBody GoogleAuthRequest request) {
        return authService.authenticateWithGoogle(request.idToken());
    }

    @PostMapping(AppConstants.AUTH_API + "/refresh")
    @Operation(summary = "Refresh LabOne bearer JWT",
            description = "Exchanges a refresh token for a new 8-hour LabOne bearer JWT and a new refresh token. "
                    + "The refresh token sent is revoked; reusing it revokes all of the user's refresh tokens.")
    public AuthTokenResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping(AppConstants.AUTH_API + "/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Sign out",
            description = "Revokes the refresh token. Always 204, even for an unknown token. "
                    + "The bearer JWT stays valid until it expires, so the client must discard it.")
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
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
