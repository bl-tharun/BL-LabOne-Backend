package com.bridgelabz.labone.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bridgelabz.labone.dto.request.DevSignInRequest;
import com.bridgelabz.labone.dto.response.AuthTokenResponse;
import com.bridgelabz.labone.security.AuthService;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.authentication.BadCredentialsException;

/** Test sign-in (D-49): only the right secret and a test-domain email get tokens, and never in prod. */
class DevSignInControllerTest {

    private static final String SECRET = "test-sign-in-secret-at-least-32-bytes-long";

    private final AuthService authService = mock(AuthService.class);

    private DevSignInController controller(String secret) {
        return new DevSignInController(authService, secret, "example.test");
    }

    @Test
    void rightSecretAndTestDomain_returnsTokens() {
        AuthTokenResponse tokens = new AuthTokenResponse("jwt", Instant.EPOCH, "refresh", Instant.EPOCH);
        when(authService.devSignIn("ml-1@example.test")).thenReturn(tokens);

        assertThat(controller(SECRET).signIn(SECRET, new DevSignInRequest("ml-1@example.test"))).isSameAs(tokens);
    }

    @Test
    void wrongOrMissingSecret_is401() {
        DevSignInRequest request = new DevSignInRequest("ml-1@example.test");

        assertThatThrownBy(() -> controller(SECRET).signIn("wrong", request))
                .isInstanceOf(BadCredentialsException.class);
        assertThatThrownBy(() -> controller(SECRET).signIn(null, request))
                .isInstanceOf(BadCredentialsException.class);
        verify(authService, never()).devSignIn(anyString());
    }

    @Test
    void emailOutsideTestDomain_is401() {
        assertThatThrownBy(() -> controller(SECRET).signIn(SECRET, new DevSignInRequest("real.person@bridgelabz.com")))
                .isInstanceOf(BadCredentialsException.class);
        assertThatThrownBy(() -> controller(SECRET).signIn(SECRET, new DevSignInRequest("x@notexample.test")))
                .isInstanceOf(BadCredentialsException.class);
        verify(authService, never()).devSignIn(anyString());
    }

    @Test
    void noSecretConfigured_isOffAnd401EvenWithEmptyHeader() {
        assertThatThrownBy(() -> controller("").signIn("", new DevSignInRequest("ml-1@example.test")))
                .isInstanceOf(BadCredentialsException.class);
        verify(authService, never()).devSignIn(anyString());
    }

    @Test
    void shortSecret_failsStartup() {
        assertThatThrownBy(() -> controller("too-short"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void controllerIsNotRegisteredInProd() {
        new ApplicationContextRunner()
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("prod"))
                .withBean(AuthService.class, () -> authService)
                .withPropertyValues("app.security.dev-sign-in.secret=" + SECRET)
                .withUserConfiguration(DevSignInController.class)
                .run(context -> assertThat(context).doesNotHaveBean(DevSignInController.class));
    }

    @Test
    void controllerIsRegisteredOutsideProd() {
        new ApplicationContextRunner()
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("staging"))
                .withBean(AuthService.class, () -> authService)
                .withPropertyValues("app.security.dev-sign-in.secret=" + SECRET)
                .withUserConfiguration(DevSignInController.class)
                .run(context -> assertThat(context).hasSingleBean(DevSignInController.class));
    }
}
