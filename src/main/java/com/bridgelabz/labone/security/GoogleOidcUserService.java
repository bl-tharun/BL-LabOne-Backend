package com.bridgelabz.labone.security;

import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.service.AppUserService;
import java.util.List;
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
 * Validates Google OIDC sign-ins against the Workspace domain and provisioned active app_user rows (AUTH-01, AUTH-05).
 */
@Service
public class GoogleOidcUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private final OidcUserService delegate = new OidcUserService();
    private final AppUserService appUserService;
    private final DesignationRepository designationRepository;
    private final String hostedDomain;

    public GoogleOidcUserService(
            AppUserService appUserService,
            DesignationRepository designationRepository,
            @Value("${app.security.hosted-domain:}") String hostedDomain) {
        this.appUserService = appUserService;
        this.designationRepository = designationRepository;
        this.hostedDomain = hostedDomain;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = delegate.loadUser(userRequest);
        return authenticateOidcUser(oidcUser);
    }

    /**
     * Enforces verified email, Workspace hosted domain (hd), active provisioning, and designation lookup.
     */
    public AppOidcUser authenticateOidcUser(OidcUser oidcUser) {
        if (!Boolean.TRUE.equals(oidcUser.getEmailVerified())) {
            throw unauthorized("Google account email is not verified");
        }

        if (hostedDomain != null && !hostedDomain.isBlank()) {
            String hd = oidcUser.getClaimAsString("hd");
            if (!hostedDomain.equalsIgnoreCase(hd)) {
                throw unauthorized("Google account must belong to " + hostedDomain);
            }
        }

        final AppUser user;
        try {
            user = appUserService.authenticateGoogleUser(oidcUser.getEmail(), oidcUser.getSubject());
        } catch (AuthenticationException ex) {
            throw unauthorized(ex.getMessage());
        }

        Designation designation = designationRepository.findById(user.getDesignationCode())
                .orElseThrow(() -> unauthorized("User designation is not configured"));

        AppUserPrincipal principal = AppUserPrincipal.from(user, designation);
        return new AppOidcUser(oidcUser, principal);
    }

    private static OAuth2AuthenticationException unauthorized(String message) {
        return new OAuth2AuthenticationException(new OAuth2Error("unauthorized_user", message, null), message);
    }

    /**
     * Bridges Spring Security's OidcUser contract with the internal AppUserPrincipal used by /api/v1/me and ScopeService.
     */
    public static final class AppOidcUser extends DefaultOidcUser {

        private final AppUserPrincipal appUser;

        public AppOidcUser(OidcUser delegate, AppUserPrincipal appUser) {
            super(
                    List.of(new SimpleGrantedAuthority("ROLE_" + appUser.designationCode())),
                    delegate.getIdToken(),
                    delegate.getUserInfo(),
                    "sub"
            );
            this.appUser = appUser;
        }

        public AppUserPrincipal appUser() {
            return appUser;
        }
    }
}
