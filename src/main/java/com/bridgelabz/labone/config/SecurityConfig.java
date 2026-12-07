package com.bridgelabz.labone.config;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.response.APIResponse;
import com.bridgelabz.labone.response.ErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import tools.jackson.databind.ObjectMapper;

/**
 * Configures Spring Security for OIDC (Google) and OAuth2 (GitHub) login.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] PUBLIC_ENDPOINTS = {
            "/actuator/health",
            "/actuator/health/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/webjars/**",
            "/oauth2/**",
            "/login/**",
            "/error"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper) {
        return http
                // OAuth2 state and OIDC nonce protect the login flow; SameSite=Lax cookies guard REST endpoints.
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        .anyRequest().authenticated()
                )
                .oauth2Login(oauth2 -> oauth2
                        .defaultSuccessUrl(AppConstants.AUTH_API + "/me", false)
                )
                .logout(logout -> logout
                        .logoutUrl(AppConstants.AUTH_API + "/logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((request, response, authentication) ->
                                writeJson(response, HttpStatus.OK,
                                        APIResponse.success(HttpStatus.OK.value(), "Logged out successfully"),
                                        objectMapper))
                )
                .exceptionHandling(ex -> ex
                        // Return JSON 401/403 for REST API calls instead of redirecting to an HTML login page.
                        .defaultAuthenticationEntryPointFor(
                                apiAuthenticationEntryPoint(objectMapper),
                                PathPatternRequestMatcher.pathPattern(AppConstants.API + "/**")
                        )
                        .accessDeniedHandler(apiAccessDeniedHandler(objectMapper))
                )
                .build();
    }

    private AuthenticationEntryPoint apiAuthenticationEntryPoint(ObjectMapper objectMapper) {
        return (request, response, authException) -> writeJson(
                response,
                HttpStatus.UNAUTHORIZED,
                ErrorResponse.of(
                        HttpStatus.UNAUTHORIZED.value(),
                        HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                        "Authentication required",
                        request.getRequestURI()
                ),
                objectMapper
        );
    }

    private AccessDeniedHandler apiAccessDeniedHandler(ObjectMapper objectMapper) {
        return (request, response, accessDeniedException) -> writeJson(
                response,
                HttpStatus.FORBIDDEN,
                ErrorResponse.of(
                        HttpStatus.FORBIDDEN.value(),
                        HttpStatus.FORBIDDEN.getReasonPhrase(),
                        "Access denied",
                        request.getRequestURI()
                ),
                objectMapper
        );
    }

    private void writeJson(HttpServletResponse response, HttpStatus status, Object body, ObjectMapper objectMapper)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
