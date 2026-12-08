package com.bridgelabz.labone.security;

import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.service.AppUserService;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

/**
 * Validates Google OIDC sign-ins against the Workspace domain and delegates active-user lookup to AppUserService.
 */
@Service
public class GoogleOidcUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private static final Logger log = LoggerFactory.getLogger(GoogleOidcUserService.class);
    private static final String GENERIC_ACCESS_DENIED = "You don't have access to LabOne";

    private final OidcUserService delegate = new OidcUserService();
    private final AppUserService appUserService;
    private final String hostedDomain;

    public GoogleOidcUserService(
            AppUserService appUserService,
            @Value("${app.security.hosted-domain:}") String hostedDomain) {
        this.appUserService = appUserService;
        this.hostedDomain = hostedDomain;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = delegate.loadUser(userRequest);
        return authenticateOidcUser(oidcUser);
    }

    /**
     * Enforces verified email, Workspace hosted domain (hd), and active provisioning via AppUserService.
     */
    public AppOidcUser authenticateOidcUser(OidcUser oidcUser) {
        if (!Boolean.TRUE.equals(oidcUser.getEmailVerified())) {
            log.warn("Google sign-in rejected: unverified email sub={}", oidcUser.getSubject());
            throw unauthorized();
        }

        if (hostedDomain != null && !hostedDomain.isBlank()) {
            String hd = oidcUser.getClaimAsString("hd");
            if (!hostedDomain.equalsIgnoreCase(hd)) {
                log.warn("Google sign-in rejected: disallowed hosted domain hd={}", hd);
                throw unauthorized();
            }
        }

        try {
            MeResponse profile = appUserService.authenticateGoogleUser(oidcUser.getEmail(), oidcUser.getSubject());
            return new AppOidcUser(oidcUser, profile);
        } catch (AuthenticationException ex) {
            throw unauthorized();
        }
    }

    private static OAuth2AuthenticationException unauthorized() {
        return new OAuth2AuthenticationException(
                new OAuth2Error("unauthorized_user", GENERIC_ACCESS_DENIED, null),
                GENERIC_ACCESS_DENIED
        );
    }

    /**
     * Bridges Spring Security's OidcUser contract with the internal MeResponse DTO without exposing JPA entities.
     */
    public static final class AppOidcUser extends DefaultOidcUser {

        private final MeResponse profile;

        public AppOidcUser(OidcUser delegate, MeResponse profile) {
            super(
                    List.of(new SimpleGrantedAuthority("ROLE_" + profile.designation().code())),
                    delegate.getIdToken(),
                    delegate.getUserInfo(),
                    "sub"
            );
            this.profile = profile;
        }

        public String userId() {
            return profile.id();
        }

        public MeResponse profile() {
            return profile;
        }
    }
}
