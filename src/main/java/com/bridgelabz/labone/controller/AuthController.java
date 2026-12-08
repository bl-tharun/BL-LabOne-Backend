package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.security.GoogleOidcUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exposes the current authenticated caller profile/scope (§6, AUTH-03) and SPA CSRF token endpoint.
 */
@RestController
@Tag(name = "Authentication", description = "Authenticated Google OIDC user profile, scope, and CSRF token")
public class AuthController {

    @GetMapping(AppConstants.ME_API)
    @Operation(summary = "Get current authenticated user",
            description = "Returns the provisioned user's id, designation, per-request §2 scope, and home page.")
    public MeResponse me(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof GoogleOidcUserService.AppOidcUser appOidcUser)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return appOidcUser.profile();
    }

    @GetMapping(AppConstants.AUTH_API + "/csrf")
    @Operation(summary = "Get CSRF token for SPA writes",
            description = "Forces Spring Security 7 deferred CSRF token generation and returns headerName and token.")
    public CsrfToken csrf(CsrfToken csrfToken) {
        return csrfToken;
    }
}
