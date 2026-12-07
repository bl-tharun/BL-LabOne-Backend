package com.bridgelabz.labone.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.Scopes;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String GOOGLE_OIDC = "googleOidc";
    private static final String GITHUB_OAUTH2 = "githubOAuth2";

    @Bean
    public OpenAPI labOneOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("LabOne API")
                        .version("v1")
                        .description("Authenticated via Google OIDC (/oauth2/authorization/google) "
                                + "or GitHub OAuth2 (/oauth2/authorization/github)."))
                .components(new Components()
                        .addSecuritySchemes(GOOGLE_OIDC, new SecurityScheme()
                                .type(SecurityScheme.Type.OAUTH2)
                                .description("Google OpenID Connect login via /oauth2/authorization/google")
                                .flows(new OAuthFlows().authorizationCode(new OAuthFlow()
                                        .authorizationUrl("https://accounts.google.com/o/oauth2/v2/auth")
                                        .tokenUrl("https://oauth2.googleapis.com/token")
                                        .scopes(new Scopes()
                                                .addString("openid", "OpenID Connect scope")
                                                .addString("profile", "User profile")
                                                .addString("email", "User email")))))
                        .addSecuritySchemes(GITHUB_OAUTH2, new SecurityScheme()
                                .type(SecurityScheme.Type.OAUTH2)
                                .description("GitHub OAuth2 login via /oauth2/authorization/github")
                                .flows(new OAuthFlows().authorizationCode(new OAuthFlow()
                                        .authorizationUrl("https://github.com/login/oauth/authorize")
                                        .tokenUrl("https://github.com/login/oauth/access_token")
                                        .scopes(new Scopes()
                                                .addString("read:user", "Read user profile")
                                                .addString("user:email", "Read user email"))))))
                .addSecurityItem(new SecurityRequirement().addList(GOOGLE_OIDC))
                .addSecurityItem(new SecurityRequirement().addList(GITHUB_OAUTH2));
    }
}
