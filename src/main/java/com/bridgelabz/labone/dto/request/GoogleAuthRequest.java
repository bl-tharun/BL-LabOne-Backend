package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload carrying a Google Identity Services ID token for sign-in.
 */
public record GoogleAuthRequest(
        @NotBlank(message = "idToken is required")
        String idToken
) {
}
