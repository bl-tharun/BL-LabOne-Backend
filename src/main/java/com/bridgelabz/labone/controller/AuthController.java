package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.response.APIResponse;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes the authenticated OIDC/OAuth2 principal details.
 */
@RestController
@RequestMapping(AppConstants.AUTH_API)
@Tag(name = "Authentication", description = "OAuth2 & OIDC authenticated user profile")
public class AuthController {

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user",
            description = "Returns the Google OIDC or GitHub OAuth2 principal for the active session.")
    public ResponseEntity<APIResponse<AuthenticatedUser>> getCurrentUser(Authentication authentication) {
        String provider = authentication instanceof OAuth2AuthenticationToken token
                ? token.getAuthorizedClientRegistrationId()
                : "unknown";
        List<String> authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        AuthenticatedUser user = switch (authentication.getPrincipal()) {
            case OidcUser oidcUser -> new AuthenticatedUser(
                    provider,
                    "OIDC",
                    oidcUser.getSubject(),
                    oidcUser.getFullName(),
                    oidcUser.getEmail(),
                    oidcUser.getEmailVerified(),
                    oidcUser.getPicture(),
                    authorities
            );
            case OAuth2User oauth2User -> new AuthenticatedUser(
                    provider,
                    "OAUTH2",
                    oauth2User.getName(),
                    resolveName(oauth2User),
                    oauth2User.getAttribute("email"),
                    null,
                    oauth2User.getAttribute("avatar_url"),
                    authorities
            );
            default -> new AuthenticatedUser(
                    provider,
                    "STANDARD",
                    authentication.getName(),
                    authentication.getName(),
                    null,
                    null,
                    null,
                    authorities
            );
        };

        return ResponseEntity.ok(APIResponse.ok("Authenticated user retrieved successfully", user));
    }

    private String resolveName(OAuth2User user) {
        String name = user.getAttribute("name");
        return (name != null && !name.isBlank()) ? name : user.getAttribute("login");
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AuthenticatedUser(
            String provider,
            String protocol,
            String subject,
            String name,
            String email,
            Boolean emailVerified,
            String pictureUrl,
            List<String> authorities
    ) {
    }
}
