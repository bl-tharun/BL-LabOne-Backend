package com.bridgelabz.labone.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.labone.config.ClockConfig;
import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.controller.AuthController;
import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.RefreshToken;
import com.bridgelabz.labone.exception.GlobalExceptionHandler;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.CoeLabRepository;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.repository.RefreshTokenRepository;
import com.bridgelabz.labone.repository.SkillRepository;
import com.bridgelabz.labone.repository.UserSkillRepository;
import com.bridgelabz.labone.service.AppUserService;
import com.bridgelabz.labone.service.AuditService;
import com.bridgelabz.labone.service.CoeLabService;
import com.bridgelabz.labone.service.DesignationService;
import com.bridgelabz.labone.service.ScopeService;
import com.bridgelabz.labone.service.impl.AppUserServiceImpl;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.MappedJwtClaimSetConverter;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringJUnitWebConfig(
        classes = {
                ClockConfig.class,
                AuthController.class,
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
        ServletWebSecurityAutoConfiguration.class
})
class SecurityConfigTest {

    private static final Instant FIXED_NOW = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private DesignationService designationService;

    @Autowired
    private AppUserService appUserService;

    @Autowired
    private ScopeService scopeService;

    @Autowired
    private JwtDecoder appJwtDecoder;

    @Autowired
    private ObjectMapper objectMapper;

    private static final JwtDecoder MOCK_GOOGLE_DECODER = mock(JwtDecoder.class);
    // In-memory refresh_token table so rotation and revocation are exercised for real.
    private static final Map<String, RefreshToken> REFRESH_TOKENS = new ConcurrentHashMap<>();

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    private MockMvc mockMvc;
    private AppUser activeEngineer;

    @BeforeEach
    void setUp() {
        reset(appUserRepository, designationService, scopeService, MOCK_GOOGLE_DECODER, refreshTokenRepository);
        REFRESH_TOKENS.clear();
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> {
            RefreshToken token = inv.getArgument(0);
            REFRESH_TOKENS.put(token.getTokenHash(), token);
            return token;
        });
        when(refreshTokenRepository.findByTokenHash(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(REFRESH_TOKENS.get((String) inv.getArgument(0))));
        when(refreshTokenRepository.revokeAllActiveForUser(anyString(), any(Instant.class))).thenAnswer(inv -> {
            String userId = inv.getArgument(0);
            Instant at = inv.getArgument(1);
            int count = 0;
            for (RefreshToken token : REFRESH_TOKENS.values()) {
                if (token.getUserId().equals(userId) && !token.isRevoked()) {
                    token.revoke(at);
                    count++;
                }
            }
            return count;
        });

        ScopeContext ceoScope = new ScopeContext(
                "ceo-uuid-001", "CEO", (short) 100, "ORG",
                Set.of("MANAGE_LOCATIONS", "MANAGE_COE_LABS", "MANAGE_PEOPLE", "VIEW_AUDIT_LOG"),
                null, null, true, Set.of(), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(ceoScope);
        when(scopeService.hasPermission(any(ScopeContext.class), anyString())).thenAnswer(inv -> {
            ScopeContext s = inv.getArgument(0);
            String perm = inv.getArgument(1);
            return s != null && s.permissions().contains(perm);
        });
        when(scopeService.canActOnRank(any(ScopeContext.class), anyString())).thenReturn(true);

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
        when(appUserRepository.bindGoogleSubjectIfNull(eq("user-uuid-001"), anyString(), any(Instant.class)))
                .thenAnswer(invocation -> activeEngineer.getGoogleSubject() == null ? 1 : 0);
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
    void unauthenticatedRequestsReturnRfc9457ProblemJsonAndStayStateless() throws Exception {
        MvcResult result = mockMvc.perform(get(AppConstants.ME_API))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Authentication required"))
                .andExpect(jsonPath("$.instance").value(AppConstants.ME_API))
                .andReturn();

        assertThat(result.getResponse().getCookies()).isEmpty();
    }

    @Test
    void googleLoginIssuesEightHourJwtWithOnlyMinimalClaims() throws Exception {
        when(MOCK_GOOGLE_DECODER.decode("valid-google-token"))
                .thenReturn(googleJwt("google-sub-001", "Sample.Engineer@BridgeLabz.com", true, "bridgelabz.com"));

        MvcResult result = mockMvc.perform(post(AppConstants.AUTH_API + "/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"valid-google-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").value(FIXED_NOW.plus(Duration.ofHours(8)).toString()))
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshExpiresAt").value(FIXED_NOW.plus(Duration.ofDays(7)).toString()))
                .andReturn();

        assertThat(result.getResponse().getCookies()).isEmpty();
        String refreshToken = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("refreshToken").asString();
        // Only the hash is stored, never the token itself.
        assertThat(REFRESH_TOKENS).containsOnlyKeys(AuthService.sha256Hex(refreshToken));
        assertThat(REFRESH_TOKENS.values()).allMatch(t -> t.getUserId().equals("user-uuid-001"));
        assertThat(activeEngineer.getGoogleSubject()).isEqualTo("google-sub-001");
        assertThat(activeEngineer.getLastLoginAt()).isEqualTo(FIXED_NOW);

        String appToken = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("token").asString();
        Jwt decodedAppJwt = appJwtDecoder.decode(appToken);
        assertThat(decodedAppJwt.getSubject()).isEqualTo("user-uuid-001");
        assertThat(decodedAppJwt.getIssuedAt()).isEqualTo(FIXED_NOW);
        assertThat(decodedAppJwt.getExpiresAt()).isEqualTo(FIXED_NOW.plus(Duration.ofHours(8)));
        assertThat(decodedAppJwt.getClaims().keySet()).containsExactlyInAnyOrder("sub", "iat", "exp");
        assertThat(decodedAppJwt.getClaims()).doesNotContainKeys("email", "name", "des");
    }

    @Test
    void googleTokenValidatorAcceptsBothGoogleIssuersAndRejectsUnexpectedIssuer() {
        OAuth2TokenValidator<Jwt> validator = AuthService.googleTokenValidator("local-google-client-id");
        MappedJwtClaimSetConverter claimConverter = MappedJwtClaimSetConverter.withDefaults(Map.of());

        Jwt httpsIssuerJwt = convertedGoogleJwt(claimConverter, "https://accounts.google.com", "local-google-client-id");
        Jwt bareIssuerJwt = convertedGoogleJwt(claimConverter, "accounts.google.com", "local-google-client-id");
        Jwt unexpectedIssuerJwt = convertedGoogleJwt(claimConverter, "https://other.example.com", "local-google-client-id");
        Jwt wrongAudienceJwt = convertedGoogleJwt(claimConverter, "https://accounts.google.com", "other-client-id");

        assertThat(validator.validate(httpsIssuerJwt).hasErrors()).isFalse();
        assertThat(validator.validate(bareIssuerJwt).hasErrors()).isFalse();
        assertThat(validator.validate(unexpectedIssuerJwt).hasErrors()).isTrue();
        assertThat(validator.validate(wrongAudienceJwt).hasErrors()).isTrue();
    }

    @Test
    void googleLoginRejectsInvalidTokenUnverifiedHostedDomainUnprovisionedAndSubjectMismatchGenerically()
            throws Exception {
        when(MOCK_GOOGLE_DECODER.decode("bad-token")).thenThrow(new JwtException("invalid signature"));
        mockMvc.perform(post(AppConstants.AUTH_API + "/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"bad-token\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("You don't have access to LabOne"));

        when(MOCK_GOOGLE_DECODER.decode("unverified"))
                .thenReturn(googleJwt("google-sub-002", "sample.engineer@bridgelabz.com", false, "bridgelabz.com"));
        mockMvc.perform(post(AppConstants.AUTH_API + "/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"unverified\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("You don't have access to LabOne"));

        when(MOCK_GOOGLE_DECODER.decode("wrong-domain"))
                .thenReturn(googleJwt("google-sub-003", "personal.user@example.com", true, "example.com"));
        mockMvc.perform(post(AppConstants.AUTH_API + "/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"wrong-domain\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("You don't have access to LabOne"));

        when(appUserRepository.findByEmail("unknown@bridgelabz.com")).thenReturn(Optional.empty());
        when(MOCK_GOOGLE_DECODER.decode("unknown-user"))
                .thenReturn(googleJwt("google-sub-004", "unknown@bridgelabz.com", true, "bridgelabz.com"));
        mockMvc.perform(post(AppConstants.AUTH_API + "/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"unknown-user\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("You don't have access to LabOne"));

        activeEngineer.setGoogleSubject("google-sub-existing");
        when(MOCK_GOOGLE_DECODER.decode("different-sub"))
                .thenReturn(googleJwt("google-sub-other", "sample.engineer@bridgelabz.com", true, "bridgelabz.com"));
        mockMvc.perform(post(AppConstants.AUTH_API + "/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"different-sub\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("You don't have access to LabOne"));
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
    void meRefreshesSection2ScopePerRequestAndRejectsDeactivatedOrMissingDesignationWith401() throws Exception {
        String bearerToken = signInSampleEngineer();

        mockMvc.perform(get(AppConstants.ME_API).header("Authorization", "Bearer " + bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope.level").value("OWN"))
                .andExpect(jsonPath("$.googleSubject").doesNotExist())
                .andExpect(jsonPath("$.pictureUrl").doesNotExist());

        // Promote user mid-session: per-request resolution reflects new §2 scope immediately.
        activeEngineer.setDesignationCode("MODULE_LEAD");
        mockMvc.perform(get(AppConstants.ME_API).header("Authorization", "Bearer " + bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.designation.code").value("MODULE_LEAD"))
                .andExpect(jsonPath("$.scope.level").value("TEAM_AND_LED_PROJECTS"));

        activeEngineer.setDesignationCode("CTO");
        mockMvc.perform(get(AppConstants.ME_API).header("Authorization", "Bearer " + bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope.level").value("BELOW_CTO"));

        activeEngineer.setDesignationCode("COO");
        mockMvc.perform(get(AppConstants.ME_API).header("Authorization", "Bearer " + bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope.level").value("ORG_BY_LOCATION"));

        activeEngineer.setDesignationCode("COE_HEAD");
        mockMvc.perform(get(AppConstants.ME_API).header("Authorization", "Bearer " + bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope.level").value("COE_LAB_AND_REPORTING_LINE"));

        // Missing designation during per-request lookup must return generic 401 problem+json, not 500.
        activeEngineer.setDesignationCode("REMOVED_CODE");
        when(designationService.getDesignationByCode("REMOVED_CODE"))
                .thenThrow(new ResourceNotFoundException("Designation", "REMOVED_CODE"));
        mockMvc.perform(get(AppConstants.ME_API).header("Authorization", "Bearer " + bearerToken))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("You don't have access to LabOne"));

        // Deactivate user mid-session: next call is rejected immediately with generic 401 RFC 9457 (AUTH-05).
        activeEngineer.setDesignationCode("SE");
        activeEngineer.setStatus("INACTIVE");
        mockMvc.perform(get(AppConstants.ME_API).header("Authorization", "Bearer " + bearerToken))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("You don't have access to LabOne"));
    }

    @Test
    void refreshRotatesTokenWithoutBearerAndRejectsReuseExpiryAndDeactivatedUser() throws Exception {
        String firstRefresh = signIn().get("refreshToken").asString();

        // No Authorization header (the JWT may have expired); a stale bearer is ignored, not rejected.
        MvcResult refreshResult = mockMvc.perform(post(AppConstants.AUTH_API + "/refresh")
                        .header("Authorization", "Bearer expired-or-garbage")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(firstRefresh)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").value(FIXED_NOW.plus(Duration.ofHours(8)).toString()))
                .andReturn();

        JsonNode refreshedJson = objectMapper.readTree(refreshResult.getResponse().getContentAsString());
        Jwt refreshedJwt = appJwtDecoder.decode(refreshedJson.get("token").asString());
        assertThat(refreshedJwt.getSubject()).isEqualTo("user-uuid-001");
        String secondRefresh = refreshedJson.get("refreshToken").asString();
        assertThat(secondRefresh).isNotEqualTo(firstRefresh);

        // Reusing the rotated token fails and revokes the whole family, including the new token.
        expectRefreshRejected(firstRefresh);
        expectRefreshRejected(secondRefresh);

        // Expired token.
        String expiring = signIn().get("refreshToken").asString();
        RefreshToken stored = REFRESH_TOKENS.get(AuthService.sha256Hex(expiring));
        REFRESH_TOKENS.put(stored.getTokenHash(), new RefreshToken(
                stored.getUserId(), stored.getTokenHash(), FIXED_NOW.minus(Duration.ofDays(8)), FIXED_NOW));
        expectRefreshRejected(expiring);

        // Deactivated user.
        String active = signIn().get("refreshToken").asString();
        activeEngineer.setStatus("INACTIVE");
        expectRefreshRejected(active);

        // Unknown token and missing body field.
        expectRefreshRejected("not-a-real-token");
        mockMvc.perform(post(AppConstants.AUTH_API + "/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void logoutRevokesRefreshTokenAndAlwaysReturns204() throws Exception {
        String refreshToken = signIn().get("refreshToken").asString();

        mockMvc.perform(post(AppConstants.AUTH_API + "/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(refreshToken)))
                .andExpect(status().isNoContent());
        expectRefreshRejected(refreshToken);

        // Repeat and unknown tokens are not errors, so a client can always sign out.
        mockMvc.perform(post(AppConstants.AUTH_API + "/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(refreshToken)))
                .andExpect(status().isNoContent());
        mockMvc.perform(post(AppConstants.AUTH_API + "/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody("not-a-real-token")))
                .andExpect(status().isNoContent());
    }

    private void expectRefreshRejected(String refreshToken) throws Exception {
        mockMvc.perform(post(AppConstants.AUTH_API + "/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(refreshToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("You don't have access to LabOne"));
    }

    private static String refreshBody(String refreshToken) {
        return "{\"refreshToken\":\"" + refreshToken + "\"}";
    }

    @Test
    void forbiddenEndpointReturnsRfc9457ProblemJson() throws Exception {
        String bearerToken = signInSampleEngineer();

        mockMvc.perform(get(AppConstants.API + "/test-ceo-only")
                        .header("Authorization", "Bearer " + bearerToken))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value("Access denied"))
                .andExpect(jsonPath("$.instance").value(AppConstants.API + "/test-ceo-only"));
    }

    @Test
    void corsAllowsAuthorizationWithoutCredentialsAndPublicEndpointsAreOpen() throws Exception {
        mockMvc.perform(options(AppConstants.ME_API)
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));

        mockMvc.perform(get("/actuator/health"))
                .andExpect(result -> {
                    int code = result.getResponse().getStatus();
                    if (code == 401 || code == 403) {
                        throw new AssertionError("Expected /actuator/health to be public, got " + code);
                    }
                });
    }

    @Test
    void googleSignInIgnoresStaleBearerHeaderAndRespectsServletPath() throws Exception {
        when(MOCK_GOOGLE_DECODER.decode("valid-google-token"))
                .thenReturn(googleJwt("google-sub-001", "sample.engineer@bridgelabz.com", true, "bridgelabz.com"));

        mockMvc.perform(post("/app" + AppConstants.AUTH_API + "/google")
                        .contextPath("/app")
                        .servletPath(AppConstants.AUTH_API + "/google")
                        .header("Authorization", "Bearer expired-or-stale-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"valid-google-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    private String signInSampleEngineer() throws Exception {
        return signIn().get("token").asString();
    }

    private JsonNode signIn() throws Exception {
        when(MOCK_GOOGLE_DECODER.decode("valid-google-token"))
                .thenReturn(googleJwt("google-sub-001", "sample.engineer@bridgelabz.com", true, "bridgelabz.com"));
        MvcResult result = mockMvc.perform(post(AppConstants.AUTH_API + "/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"valid-google-token\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private static Jwt googleJwt(String subject, String email, boolean verified, String hostedDomain) {
        return new Jwt(
                "mock-google-id-token",
                FIXED_NOW,
                FIXED_NOW.plusSeconds(3600),
                Map.of("alg", "RS256"),
                Map.of(
                        "sub", subject,
                        "email", email,
                        "email_verified", verified,
                        "hd", hostedDomain
                )
        );
    }

    private static Jwt convertedGoogleJwt(MappedJwtClaimSetConverter converter, String issuer, String clientId) {
        Map<String, Object> rawClaims = Map.of(
                "iss", issuer,
                "aud", List.of(clientId),
                "sub", "google-sub-001",
                "iat", FIXED_NOW.getEpochSecond(),
                "exp", FIXED_NOW.plusSeconds(3600).getEpochSecond()
        );
        return Jwt.withTokenValue("mock-google-id-token")
                .header("alg", "RS256")
                .claims(claims -> claims.putAll(converter.convert(rawClaims)))
                .build();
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
        DesignationRepository designationRepository() {
            return mock(DesignationRepository.class);
        }

        @Bean
        SkillRepository skillRepository() {
            return mock(SkillRepository.class);
        }

        @Bean
        UserSkillRepository userSkillRepository() {
            return mock(UserSkillRepository.class);
        }

        @Bean
        CoeLabRepository coeLabRepository() {
            return mock(CoeLabRepository.class);
        }

        @Bean
        CoeLabService coeLabService() {
            return mock(CoeLabService.class);
        }

        @Bean
        AuditService auditService() {
            return mock(AuditService.class);
        }

        @Bean
        DesignationService designationService() {
            return mock(DesignationService.class);
        }

        @Bean
        ScopeService scopeService() {
            return mock(ScopeService.class);
        }

        @Bean
        RefreshTokenRepository refreshTokenRepository() {
            return mock(RefreshTokenRepository.class);
        }

        @Bean
        @Primary
        AuthService authService(
                AppUserService appUserService,
                RefreshTokenRepository refreshTokenRepository,
                JwtEncoder appJwtEncoder,
                AuthProperties authProperties,
                Clock testClock) {
            return new AuthService(appUserService, refreshTokenRepository, appJwtEncoder, authProperties, testClock,
                    MOCK_GOOGLE_DECODER);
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
