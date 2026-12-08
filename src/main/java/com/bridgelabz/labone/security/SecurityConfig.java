package com.bridgelabz.labone.security;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.service.AppUserService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.ObjectMapper;

/**
 * Configures Google-only OAuth2/OIDC login, SPA CSRF, per-request active-user refresh, CORS, and RFC 9457 errors.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);
    private static final String GENERIC_ACCESS_DENIED = "You don't have access to LabOne";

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
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            ClientRegistrationRepository clientRegistrationRepository,
            GoogleOidcUserService googleOidcUserService,
            AppUserService appUserService,
            ObjectMapper objectMapper,
            @Value("${app.security.hosted-domain:}") String hostedDomain,
            @Value("${app.security.frontend-url}") String frontendUrl,
            @Value("${server.servlet.session.cookie.same-site:none}") String cookieSameSite,
            @Value("${server.servlet.session.cookie.secure:true}") boolean cookieSecure) {
        AuthenticationEntryPoint apiEntryPoint = problemAuthenticationEntryPoint(objectMapper);
        AccessDeniedHandler accessDeniedHandler = problemAccessDeniedHandler(objectMapper);
        CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepository.setCookieCustomizer(cookie -> cookie.sameSite(cookieSameSite).secure(cookieSecure));

        return http
                // Follow Spring Security 7 SPA CSRF pattern while supporting both XSRF-TOKEN cookie reads
                // (same-site) and GET /api/v1/auth/csrf JSON token reads (cross-site Render SPA).
                .csrf(csrf -> csrf
                        .spa()
                        .csrfTokenRepository(csrfRepository)
                        .csrfTokenRequestHandler(spaAndCrossSiteCsrfHandler())
                )
                .cors(Customizer.withDefaults())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, AppConstants.AUTH_API + "/csrf").permitAll()
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        .anyRequest().authenticated()
                )
                .oauth2Login(oauth2 -> oauth2
                        .authorizationEndpoint(auth -> auth
                                .authorizationRequestResolver(
                                        googleAuthorizationRequestResolver(clientRegistrationRepository, hostedDomain)))
                        .userInfoEndpoint(userInfo -> userInfo.oidcUserService(googleOidcUserService))
                        .defaultSuccessUrl(frontendUrl, true)
                        .failureHandler((request, response, exception) -> {
                            log.warn("OAuth2 login failure: {}", exception.getMessage());
                            String targetUrl = UriComponentsBuilder.fromUriString(frontendUrl)
                                    .queryParam("authError", GENERIC_ACCESS_DENIED)
                                    .build()
                                    .encode()
                                    .toUriString();
                            response.sendRedirect(targetUrl);
                        })
                )
                .logout(logout -> logout
                        .logoutUrl(AppConstants.AUTH_API + "/logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID", "XSRF-TOKEN")
                        .logoutSuccessHandler((request, response, authentication) ->
                                response.setStatus(HttpStatus.NO_CONTENT.value()))
                )
                .exceptionHandling(ex -> ex
                        // Return RFC 9457 problem+json for API callers instead of redirecting to Google login.
                        .defaultAuthenticationEntryPointFor(
                                apiEntryPoint,
                                PathPatternRequestMatcher.pathPattern(AppConstants.API + "/**")
                        )
                        .accessDeniedHandler(accessDeniedHandler)
                )
                .addFilterAfter(activeUserEnforcementFilter(appUserService, apiEntryPoint),
                        OAuth2LoginAuthenticationFilter.class)
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins}") List<String> allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins.stream().map(String::trim).filter(s -> !s.isEmpty()).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration(AppConstants.API + "/**", config);
        return source;
    }

    private CsrfTokenRequestHandler spaAndCrossSiteCsrfHandler() {
        XorCsrfTokenRequestAttributeHandler xorHandler = new XorCsrfTokenRequestAttributeHandler();
        xorHandler.setCsrfRequestAttributeName(null);
        CsrfTokenRequestAttributeHandler plainHandler = new CsrfTokenRequestAttributeHandler();

        return new CsrfTokenRequestHandler() {
            @Override
            public void handle(HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> csrfToken) {
                xorHandler.handle(request, response, csrfToken);
            }

            @Override
            public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
                String decoded = xorHandler.resolveCsrfTokenValue(request, csrfToken);
                return decoded != null ? decoded : plainHandler.resolveCsrfTokenValue(request, csrfToken);
            }
        };
    }

    private OAuth2AuthorizationRequestResolver googleAuthorizationRequestResolver(
            ClientRegistrationRepository registrations,
            String hostedDomain) {
        DefaultOAuth2AuthorizationRequestResolver resolver = new DefaultOAuth2AuthorizationRequestResolver(
                registrations, OAuth2AuthorizationRequestRedirectFilter.DEFAULT_AUTHORIZATION_REQUEST_BASE_URI);
        resolver.setAuthorizationRequestCustomizer(builder -> {
            // Send hd hint to Google so the account chooser emphasizes the company Workspace domain (AUTH-01).
            if (hostedDomain != null && !hostedDomain.isBlank()) {
                builder.additionalParameters(params -> params.put("hd", hostedDomain));
            }
        });
        return resolver;
    }

    private OncePerRequestFilter activeUserEnforcementFilter(
            AppUserService appUserService,
            AuthenticationEntryPoint entryPoint) {
        return new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(
                    HttpServletRequest request,
                    HttpServletResponse response,
                    FilterChain filterChain) throws ServletException, IOException {
                Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
                if (authentication instanceof OAuth2AuthenticationToken oauthToken
                        && oauthToken.getPrincipal() instanceof GoogleOidcUserService.AppOidcUser appOidcUser) {
                    try {
                        // Re-resolve active status, designation, and §2 scope per request so promotions or
                        // deactivations apply immediately without waiting for re-login (AUTH-03, AUTH-05).
                        MeResponse freshProfile = appUserService.getActiveUserProfile(appOidcUser.userId());
                        GoogleOidcUserService.AppOidcUser refreshedPrincipal =
                                new GoogleOidcUserService.AppOidcUser(appOidcUser, freshProfile);
                        OAuth2AuthenticationToken refreshedAuth = new OAuth2AuthenticationToken(
                                refreshedPrincipal,
                                refreshedPrincipal.getAuthorities(),
                                oauthToken.getAuthorizedClientRegistrationId()
                        );
                        SecurityContextHolder.getContext().setAuthentication(refreshedAuth);
                    } catch (AuthenticationException ex) {
                        SecurityContextHolder.clearContext();
                        HttpSession session = request.getSession(false);
                        if (session != null) {
                            session.invalidate();
                        }
                        entryPoint.commence(request, response, ex);
                        return;
                    }
                }
                filterChain.doFilter(request, response);
            }
        };
    }

    private AuthenticationEntryPoint problemAuthenticationEntryPoint(ObjectMapper objectMapper) {
        return (request, response, authException) -> {
            // Never reveal whether a user exists or is deactivated in 401 error details.
            String detail = GENERIC_ACCESS_DENIED.equals(authException != null ? authException.getMessage() : null)
                    ? GENERIC_ACCESS_DENIED
                    : "Authentication required";
            writeProblem(request, response, HttpStatus.UNAUTHORIZED, detail, objectMapper);
        };
    }

    private AccessDeniedHandler problemAccessDeniedHandler(ObjectMapper objectMapper) {
        return (request, response, accessDeniedException) ->
                writeProblem(request, response, HttpStatus.FORBIDDEN, "Access denied", objectMapper);
    }

    private void writeProblem(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String detail,
            ObjectMapper objectMapper) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("about:blank"));
        problem.setTitle(status.getReasonPhrase());
        problem.setInstance(URI.create(request.getRequestURI()));

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(problem));
    }
}
