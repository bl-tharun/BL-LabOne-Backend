package com.bridgelabz.labone.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.controller.AuthController;
import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.exception.GlobalExceptionHandler;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.service.AppUserService;
import com.bridgelabz.labone.service.DesignationService;
import com.bridgelabz.labone.service.impl.AppUserServiceImpl;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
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
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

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

    private static final Instant FIXED_NOW = Instant.parse("2026-12-08T06:00:00Z");

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private DesignationService designationService;

    @Autowired
    private AppUserService appUserService;

    @Autowired
    private GoogleOidcUserService googleOidcUserService;

    @Autowired
    private ClientRegistrationRepository clientRegistrationRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;
    private AppUser activeEngineer;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();

        activeEngineer = new AppUser();
        activeEngineer.setId("user-uuid-001");
        activeEngineer.setEmail("Sample.Engineer@BridgeLabz.com");
        activeEngineer.setFullName("Sample Engineer");
        activeEngineer.setDesignationCode("SE");
        activeEngineer.setLocationId("loc-uuid-001");
        activeEngineer.setCoeLabId("coe-uuid-001");
        activeEngineer.setStatus("ACTIVE");

        when(appUserRepository.findByEmail("sample.engineer@bridgelabz.com"))
                .thenReturn(Optional.of(activeEngineer));
        when(appUserRepository.findById("user-uuid-001"))
                .thenReturn(Optional.of(activeEngineer));
        when(appUserRepository.save(any(AppUser.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(designationService.getDesignationByCode("SE"))
                .thenReturn(new DesignationResponse("SE", "Software Engineer", (short) 20, "my_day", true));
        when(designationService.getDesignationByCode("MODULE_LEAD"))
                .thenReturn(new DesignationResponse("MODULE_LEAD", "Module Lead", (short) 50, "dashboard", false));
        when(designationService.getDesignationByCode("CTO"))
                .thenReturn(new DesignationResponse("CTO", "Chief Technology Officer", (short) 90, "dashboard", false));
        when(designationService.getDesignationByCode("COO"))
                .thenReturn(new DesignationResponse("COO", "Chief Operating Officer", (short) 80, "dashboard", false));
        when(designationService.getDesignationByCode("COE_HEAD"))
                .thenReturn(new DesignationResponse("COE_HEAD", "Centre of Excellence Lab Head", (short) 70, "dashboard", false));
    }

    @Test
    void unauthenticatedMeReturnsRfc9457ProblemJson() throws Exception {
        mockMvc.perform(get(AppConstants.ME_API))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Authentication required"))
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
    void googleOidcUserServiceUsesGenericErrorsLowercasesEmailAndUsesClock() {
        OidcUser validOidc = oidcUser("google-sub-001", "Sample.Engineer@BridgeLabz.com", true, "bridgelabz.com");
        GoogleOidcUserService.AppOidcUser principal = googleOidcUserService.authenticateOidcUser(validOidc);

        assertThat(principal.userId()).isEqualTo("user-uuid-001");
        assertThat(principal.profile().email()).isEqualTo("sample.engineer@bridgelabz.com");
        assertThat(activeEngineer.getLastLoginAt()).isEqualTo(FIXED_NOW);

        when(appUserRepository.findByEmail("unknown@bridgelabz.com")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> googleOidcUserService.authenticateOidcUser(
                oidcUser("google-sub-002", "unknown@bridgelabz.com", true, "bridgelabz.com")))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .hasMessage("You don't have access to LabOne");

        assertThatThrownBy(() -> googleOidcUserService.authenticateOidcUser(
                oidcUser("google-sub-003", "personal.user@example.com", true, "example.com")))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .hasMessage("You don't have access to LabOne");

        assertThatThrownBy(() -> googleOidcUserService.authenticateOidcUser(
                oidcUser("google-sub-004", "sample.engineer@bridgelabz.com", false, "bridgelabz.com")))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .hasMessage("You don't have access to LabOne");

        activeEngineer.setStatus("INACTIVE");
        assertThatThrownBy(() -> googleOidcUserService.authenticateOidcUser(validOidc))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .hasMessage("You don't have access to LabOne");
    }

    @Test
    void createAppUserNormalizesMixedCaseEmailForCaseSensitiveSchema() {
        when(appUserRepository.existsByEmail("first.last@bridgelabz.com")).thenReturn(false);

        AppUserRequest request = new AppUserRequest();
        request.setEmail("First.Last@BridgeLabz.com");
        request.setFullName("First Last");
        request.setDesignationCode("SE");

        AppUserResponse created = appUserService.createAppUser(request);
        assertThat(created.getEmail()).isEqualTo("first.last@bridgelabz.com");
    }

    @Test
    void scopeMatchesSection2AndRefreshesPerRequestOnPromotionAndDeactivation() throws Exception {
        GoogleOidcUserService.AppOidcUser principal = googleOidcUserService.authenticateOidcUser(
                oidcUser("google-sub-001", "sample.engineer@bridgelabz.com", true, "bridgelabz.com"));
        OAuth2AuthenticationToken authToken =
                new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");

        mockMvc.perform(get(AppConstants.ME_API).with(authentication(authToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope.level").value("OWN"))
                .andExpect(jsonPath("$.googleSubject").doesNotExist())
                .andExpect(jsonPath("$.pictureUrl").doesNotExist());

        // Promote user mid-session: per-request resolution reflects new §2 scope immediately.
        activeEngineer.setDesignationCode("MODULE_LEAD");
        mockMvc.perform(get(AppConstants.ME_API).with(authentication(authToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.designation.code").value("MODULE_LEAD"))
                .andExpect(jsonPath("$.scope.level").value("TEAM_AND_LED_PROJECTS"));

        activeEngineer.setDesignationCode("CTO");
        mockMvc.perform(get(AppConstants.ME_API).with(authentication(authToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope.level").value("BELOW_CTO"));

        activeEngineer.setDesignationCode("COO");
        mockMvc.perform(get(AppConstants.ME_API).with(authentication(authToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope.level").value("ORG_BY_LOCATION"));

        activeEngineer.setDesignationCode("COE_HEAD");
        mockMvc.perform(get(AppConstants.ME_API).with(authentication(authToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope.level").value("COE_LAB_AND_REPORTING_LINE"));

        // Deactivate user mid-session: next call is rejected with generic 401 RFC 9457 (AUTH-05).
        activeEngineer.setStatus("INACTIVE");
        mockMvc.perform(get(AppConstants.ME_API).with(authentication(authToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("You don't have access to LabOne"));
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
    void spaCsrfTokenEndpointWritesCookieAndProtectsLogout() throws Exception {
        GoogleOidcUserService.AppOidcUser principal = googleOidcUserService.authenticateOidcUser(
                oidcUser("google-sub-001", "sample.engineer@bridgelabz.com", true, "bridgelabz.com"));
        OAuth2AuthenticationToken authToken =
                new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");

        MockHttpSession session = new MockHttpSession();
        MvcResult csrfResult = mockMvc.perform(get(AppConstants.AUTH_API + "/csrf").session(session))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String tokenValue = objectMapper.readTree(csrfResult.getResponse().getContentAsString())
                .get("token").asString();

        // Missing CSRF token on POST must fail with 403 problem+json.
        mockMvc.perform(post(AppConstants.AUTH_API + "/logout")
                        .session(session)
                        .with(authentication(authToken)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // Sending the SPA CSRF header + cookie succeeds.
        mockMvc.perform(post(AppConstants.AUTH_API + "/logout")
                        .session(session)
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", tokenValue)
                        .with(authentication(authToken)))
                .andExpect(status().isNoContent());
    }

    @Test
    void corsAllowsConfiguredOriginAndPublicEndpointsAreOpen() throws Exception {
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
                FIXED_NOW,
                FIXED_NOW.plusSeconds(3600),
                Map.of(
                        "sub", subject,
                        "email", email,
                        "email_verified", verified,
                        "hd", hostedDomain
                )
        );
        return new DefaultOidcUser(List.of(), idToken, "sub");
    }

    @TestConfiguration
    static class TestBeans {

        @Bean
        @Primary
        Clock testClock() {
            return Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        }

        @Bean
        AppUserRepository appUserRepository() {
            return mock(AppUserRepository.class);
        }

        @Bean
        DesignationService designationService() {
            return mock(DesignationService.class);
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
