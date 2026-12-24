package com.bridgelabz.labone.security;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.service.AppUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.ObjectMapper;

/**
 * Configures stateless HS256 bearer-JWT security, per-request active-user lookup, CORS, and RFC 9457 error responses.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(AuthProperties.class)
public class SecurityConfig {

    private static final String GENERIC_ACCESS_DENIED = "You don't have access to LabOne";
    private static final int MIN_JWT_SECRET_BYTES = 32;

    // Public auth endpoints that authenticate via request body (Google ID token, refresh token, or dev secret)
    // rather than an Authorization Bearer JWT; ignoring stale/expired Bearer headers prevents spurious 401s.
    private static final Set<String> REFRESH_TOKEN_ENDPOINTS = Set.of(
            AppConstants.AUTH_API + "/refresh",
            AppConstants.AUTH_API + "/logout"
    );
    private static final Set<String> BEARER_IGNORED_ENDPOINTS = Set.of(
            AppConstants.AUTH_API + "/google",
            AppConstants.AUTH_API + "/refresh",
            AppConstants.AUTH_API + "/logout",
            AppConstants.DEV_SIGN_IN_API
    );

    private static final String[] PUBLIC_ENDPOINTS = {
            "/actuator/health",
            "/actuator/health/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/webjars/**",
            "/error"
    };

    @Bean
    public JwtEncoder appJwtEncoder(AuthProperties authProperties) {
        return NimbusJwtEncoder.withSecretKey(hmacSecretKey(authProperties)).build();
    }

    @Bean
    public JwtDecoder appJwtDecoder(AuthProperties authProperties) {
        return NimbusJwtDecoder.withSecretKey(hmacSecretKey(authProperties))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtDecoder appJwtDecoder,
            AppUserService appUserService,
            ObjectMapper objectMapper) {
        AuthenticationEntryPoint apiEntryPoint = problemAuthenticationEntryPoint(objectMapper);
        AccessDeniedHandler accessDeniedHandler = problemAccessDeniedHandler(objectMapper);

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(apiEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.POST, AppConstants.AUTH_API + "/google").permitAll()
                        .requestMatchers(HttpMethod.POST, REFRESH_TOKEN_ENDPOINTS.toArray(String[]::new)).permitAll()
                        .requestMatchers(HttpMethod.POST, AppConstants.DEV_SIGN_IN_API).permitAll()
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .bearerTokenResolver(ignoreBearerOnRefreshTokenEndpoints())
                        .authenticationEntryPoint(apiEntryPoint)
                        .jwt(jwt -> jwt
                                .decoder(appJwtDecoder)
                                .jwtAuthenticationConverter(activeUserJwtConverter(appUserService))))
                .build();
    }

    /**
     * Skips Bearer JWT extraction on auth/refresh/logout/dev-sign-in endpoints so an expired or stale
     * {@code Authorization} header does not fail authentication before the endpoint's own token/secret check runs.
     */
    private static BearerTokenResolver ignoreBearerOnRefreshTokenEndpoints() {
        BearerTokenResolver defaultResolver = new DefaultBearerTokenResolver();
        return request -> BEARER_IGNORED_ENDPOINTS.contains(resolveApplicationPath(request))
                ? null
                : defaultResolver.resolve(request);
    }

    private static String resolveApplicationPath(HttpServletRequest request) {
        // Prefer servletPath so a configured server.servlet.context-path does not break path matching.
        String servletPath = request.getServletPath();
        return (servletPath != null && !servletPath.isEmpty()) ? servletPath : request.getRequestURI();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins}") List<String> allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        List<String> normalizedOrigins = allowedOrigins.stream()
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
        config.setAllowedOrigins(normalizedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept",
                AppConstants.DEV_SIGN_IN_SECRET_HEADER));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration(AppConstants.API + "/**", config);
        return source;
    }

    private Converter<Jwt, AbstractAuthenticationToken> activeUserJwtConverter(AppUserService appUserService) {
        return jwt -> {
            String userId = jwt.getSubject();
            if (userId == null || userId.isBlank()) {
                throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
            }
            // Re-resolve active status, designation, and §2 scope per request so promotions or
            // deactivations apply immediately without waiting for token expiry (AUTH-03, AUTH-05).
            MeResponse profile = appUserService.getActiveUserProfile(userId);
            List<GrantedAuthority> authorities = List.of(
                    new SimpleGrantedAuthority("ROLE_" + profile.designation().code()));
            return new UsernamePasswordAuthenticationToken(profile, jwt, authorities);
        };
    }

    private SecretKey hmacSecretKey(AuthProperties authProperties) {
        String secret = authProperties.jwt() != null ? authProperties.jwt().secret() : null;
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be configured");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_JWT_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes for HS256");
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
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
