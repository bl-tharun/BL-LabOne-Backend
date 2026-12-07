package com.bridgelabz.labone.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.controller.AuthController;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.exception.GlobalExceptionHandler;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.service.impl.AppUserServiceImpl;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.security.oauth2.client.autoconfigure.OAuth2ClientAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;

@SpringJUnitWebConfig(
        classes = {
                AuthController.class,
                GoogleOidcUserService.class,
                AppUserServiceImpl.class,
                GlobalExceptionHandler.class,
                SecurityConfig.class,
                SecurityConfigTest.TestBeans.class,
                SecurityConfigTest.AdminOnlyProbeController.class
        },
        initializers = ConfigDataApplicationContextInitializer.class
)
@ImportAutoConfiguration({
        DispatcherServletAutoConfiguration.class,
        WebMvcAutoConfiguration.class,
        HttpMessageConvertersAutoConfiguration.class,
        JacksonAutoConfiguration.class,
        SecurityAutoConfiguration.class,
        ServletWebSecurityAutoConfiguration.class,
        OAuth2ClientAutoConfiguration.class
})
class SecurityConfigTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private DesignationRepository designationRepository;

    @Autowired
    private GoogleOidcUserService googleOidcUserService;

    @Autowired
    private ClientRegistrationRepository clientRegistrationRepository;

    private MockMvc mockMvc;
    private AppUser activeEngineer;
    private Designation engineerDesignation;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();

        activeEngineer = new AppUser();
        activeEngineer.setId("user-uuid-001");
        activeEngineer.setEmail("sample.engineer@bridgelabz.com");
        activeEngineer.setFullName("Sample Engineer");
        activeEngineer.setDesignationCode("SE");
        activeEngineer.setLocationId("loc-uuid-001");
        activeEngineer.setCoeLabId("coe-uuid-001");
        activeEngineer.setStatus("ACTIVE");

        engineerDesignation = new Designation("SE", "Software Engineer", (short) 20, "my_day", true);

        when(appUserRepository.findByEmail("sample.engineer@bridgelabz.com"))
                .thenReturn(Optional.of(activeEngineer));
        when(appUserRepository.findById("user-uuid-001"))
                .thenReturn(Optional.of(activeEngineer));
        when(appUserRepository.save(any(AppUser.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(designationRepository.findById("SE"))
                .thenReturn(Optional.of(engineerDesignation));
    }

    @Test
    void unauthenticatedMeReturnsRfc9457ProblemJson() throws Exception {
        mockMvc.perform(get(AppConstants.ME_API))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(jsonPath("$.instance").value(AppConstants.ME_API));
    }

    @Test
    void googleAuthorizationRedirectsWithHostedDomainHintAndGitHubIsAbsent() throws Exception {
        assertThat(clientRegistrationRepository.findByRegistrationId("google")).isNotNull();
        assertThat(clientRegistrationRepository.findByRegistrationId("github")).isNull();

        mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("https://accounts.google.com/o/oauth2/v2/auth")))
                .andExpect(header().string("Location", containsString("hd=bridgelabz.com")));
    }

    @Test
    void googleOidcUserServiceEnforcesProvisioningActiveStatusAndWorkspaceDomain() {
        OidcUser validOidc = oidcUser("google-sub-001", "sample.engineer@bridgelabz.com", true, "bridgelabz.com");
        GoogleOidcUserService.AppOidcUser principal = googleOidcUserService.authenticateOidcUser(validOidc);

        assertThat(principal.appUser().id()).isEqualTo("user-uuid-001");
        assertThat(principal.appUser().designationCode()).isEqualTo("SE");
        assertThat(principal.appUser().scopeLevel()).isEqualTo("OWN");

        when(appUserRepository.findByEmail("unknown@bridgelabz.com")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> googleOidcUserService.authenticateOidcUser(
                oidcUser("google-sub-002", "unknown@bridgelabz.com", true, "bridgelabz.com")))
                .isInstanceOf(OAuth2AuthenticationException.class);

        assertThatThrownBy(() -> googleOidcUserService.authenticateOidcUser(
                oidcUser("google-sub-003", "personal.user@example.com", true, "example.com")))
                .isInstanceOf(OAuth2AuthenticationException.class);

        assertThatThrownBy(() -> googleOidcUserService.authenticateOidcUser(
                oidcUser("google-sub-004", "sample.engineer@bridgelabz.com", false, "bridgelabz.com")))
                .isInstanceOf(OAuth2AuthenticationException.class);

        activeEngineer.setStatus("INACTIVE");
        assertThatThrownBy(() -> googleOidcUserService.authenticateOidcUser(validOidc))
                .isInstanceOf(OAuth2AuthenticationException.class);
    }

    @Test
    void authenticatedUserReceivesMinimalMeResponseAndLosesAccessImmediatelyWhenDeactivated() throws Exception {
        GoogleOidcUserService.AppOidcUser principal = googleOidcUserService.authenticateOidcUser(
                oidcUser("google-sub-001", "sample.engineer@bridgelabz.com", true, "bridgelabz.com"));
        OAuth2AuthenticationToken authToken =
                new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");

        mockMvc.perform(get(AppConstants.ME_API).with(authentication(authToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("user-uuid-001"))
                .andExpect(jsonPath("$.fullName").value("Sample Engineer"))
                .andExpect(jsonPath("$.email").value("sample.engineer@bridgelabz.com"))
                .andExpect(jsonPath("$.designation.code").value("SE"))
                .andExpect(jsonPath("$.scope.level").value("OWN"))
                .andExpect(jsonPath("$.homePage").value("my_day"))
                .andExpect(jsonPath("$.googleSubject").doesNotExist())
                .andExpect(jsonPath("$.pictureUrl").doesNotExist());

        // Deactivate user mid-session: next request must be rejected with 401 RFC 9457 immediately (AUTH-05).
        activeEngineer.setStatus("INACTIVE");

        mockMvc.perform(get(AppConstants.ME_API).with(authentication(authToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void forbiddenEndpointReturnsRfc9457ProblemJson() throws Exception {
        GoogleOidcUserService.AppOidcUser principal = googleOidcUserService.authenticateOidcUser(
                oidcUser("google-sub-001", "sample.engineer@bridgelabz.com", true, "bridgelabz.com"));
        OAuth2AuthenticationToken authToken =
                new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");

        mockMvc.perform(get(AppConstants.API + "/test-ceo-only").with(authentication(authToken)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.instance").value(AppConstants.API + "/test-ceo-only"));
    }

    @Test
    void logoutWithCsrfReturnsNoContentAndCorsAllowsConfiguredOrigin() throws Exception {
        GoogleOidcUserService.AppOidcUser principal = googleOidcUserService.authenticateOidcUser(
                oidcUser("google-sub-001", "sample.engineer@bridgelabz.com", true, "bridgelabz.com"));
        OAuth2AuthenticationToken authToken =
                new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");

        mockMvc.perform(post(AppConstants.AUTH_API + "/logout").with(authentication(authToken)).with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(options(AppConstants.ME_API)
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "X-XSRF-TOKEN"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        mockMvc.perform(get("/actuator/health"))
                .andExpect(result -> {
                    int code = result.getResponse().getStatus();
                    if (code == 401 || code == 403) {
                        throw new AssertionError("Expected /actuator/health to be public, got " + code);
                    }
                });
    }

    private static OidcUser oidcUser(String subject, String email, boolean verified, String hostedDomain) {
        OidcIdToken idToken = new OidcIdToken(
                "mock-google-id-token",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of(
                        "sub", subject,
                        "email", email,
                        "email_verified", verified,
                        "hd", hostedDomain
                )
        );
        return new DefaultOidcUser(java.util.List.of(), idToken, "sub");
    }

    @TestConfiguration
    static class TestBeans {

        @Bean
        AppUserRepository appUserRepository() {
            return mock(AppUserRepository.class);
        }

        @Bean
        DesignationRepository designationRepository() {
            return mock(DesignationRepository.class);
        }
    }

    @RestController
    static class AdminOnlyProbeController {

        @GetMapping(AppConstants.API + "/test-ceo-only")
        @PreAuthorize("hasRole('CEO')")
        String ceoOnly() {
            return "ok";
        }
    }
}
