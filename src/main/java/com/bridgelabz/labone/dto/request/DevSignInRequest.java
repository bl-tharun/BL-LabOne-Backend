package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for the test sign-in endpoint: the email of a test user to sign in as.
 */
public record DevSignInRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address")
        String email
) {
}
