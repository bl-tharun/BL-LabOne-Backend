package com.bridgelabz.labone.config;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.controller.AuthController;
import java.util.List;
import java.util.Map;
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
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringJUnitWebConfig(
        classes = {AuthController.class, SecurityConfig.class},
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

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void unauthenticatedApiRequestReturns401Json() throws Exception {
        mockMvc.perform(get(AppConstants.AUTH_API + "/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Content-Type", startsWith(MediaType.APPLICATION_JSON_VALUE)))
                .andExpect(jsonPath("$.statusCode").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Authentication required"))
                .andExpect(jsonPath("$.path").value(AppConstants.AUTH_API + "/me"));
    }

    @Test
    void publicSwaggerAndHealthEndpointsArePermitted() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    if (status == 401 || status == 302) {
                        throw new AssertionError("Expected /actuator/health to be permitted, got " + status);
                    }
                });
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    if (status == 401 || status == 302) {
                        throw new AssertionError("Expected /swagger-ui/index.html to be permitted, got " + status);
                    }
                });
    }

    @Test
    void googleOidcAuthorizationRedirectsToGoogle() throws Exception {
        mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", startsWith("https://accounts.google.com/o/oauth2/v2/auth")));
    }

    @Test
    void githubOAuth2AuthorizationRedirectsToGitHub() throws Exception {
        mockMvc.perform(get("/oauth2/authorization/github"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", startsWith("https://github.com/login/oauth/authorize")));
    }

    @Test
    void authenticatedGoogleOidcUserReceivesOidcProfile() throws Exception {
        mockMvc.perform(get(AppConstants.AUTH_API + "/me")
                        .with(oidcLogin().idToken(token -> token
                                .subject("google-sub-123")
                                .claim("name", "Ada Lovelace")
                                .claim("email", "ada@example.com")
                                .claim("email_verified", true)
                                .claim("picture", "https://example.com/ada.png"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.data.protocol").value("OIDC"))
                .andExpect(jsonPath("$.data.subject").value("google-sub-123"))
                .andExpect(jsonPath("$.data.name").value("Ada Lovelace"))
                .andExpect(jsonPath("$.data.email").value("ada@example.com"))
                .andExpect(jsonPath("$.data.emailVerified").value(true));
    }

    @Test
    void authenticatedGitHubOAuth2UserReceivesOAuth2Profile() throws Exception {
        DefaultOAuth2User githubUser = new DefaultOAuth2User(
                List.of(),
                Map.of(
                        "id", 42,
                        "login", "octocat",
                        "name", "The Octocat",
                        "email", "octocat@github.com",
                        "avatar_url", "https://avatars.githubusercontent.com/u/42"
                ),
                "id"
        );

        mockMvc.perform(get(AppConstants.AUTH_API + "/me")
                        .with(oauth2Login().oauth2User(githubUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.data.protocol").value("OAUTH2"))
                .andExpect(jsonPath("$.data.subject").value("42"))
                .andExpect(jsonPath("$.data.name").value("The Octocat"))
                .andExpect(jsonPath("$.data.email").value("octocat@github.com"));
    }

    @Test
    void logoutReturnsJsonOk() throws Exception {
        mockMvc.perform(post(AppConstants.AUTH_API + "/logout").with(oidcLogin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.message").value("Logged out successfully"));
    }
}
