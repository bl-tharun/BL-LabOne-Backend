package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.security.GoogleOidcUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exposes the current authenticated caller's internal profile, designation, scope, and home view (§6, AUTH-03).
 */
@RestController
@Tag(name = "Authentication", description = "Authenticated Google OIDC user profile and scope")
public class AuthController {

    @GetMapping(AppConstants.ME_API)
    @Operation(summary = "Get current authenticated user",
            description = "Returns the provisioned user's id, designation, resolved scope, and home page (AUTH-03).")
    public MeResponse me(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof GoogleOidcUserService.AppOidcUser appOidcUser)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return appOidcUser.appUser().toMeResponse();
    }
}
