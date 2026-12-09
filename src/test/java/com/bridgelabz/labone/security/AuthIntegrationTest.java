package com.bridgelabz.labone.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.service.AppUserService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Verifies mixed-case email creation, Google sign-in, google_subject binding, and active-status checks on TiDB.
 */
class AuthIntegrationTest extends IntegrationTest {

    @Autowired
    private AppUserService appUserService;

    @Autowired
    private AppUserRepository appUserRepository;

    @Test
    void createsMixedCaseUserAuthenticatesLowercaseAndRejectsDeactivatedUser() {
        AppUser ceo = new AppUser();
        ceo.setEmail("ceo-auth-it-" + UUID.randomUUID() + "@example.test");
        ceo.setFullName("Auth IT CEO");
        ceo.setDesignationCode("CEO");
        ceo.setLocationId("e11d9569-f075-11f1-95c0-d6fb7ec8ddca");
        ceo.setStatus("ACTIVE");
        ceo = appUserRepository.save(ceo);

        MeResponse ceoMe = new MeResponse(
                ceo.getId(), ceo.getFullName(), ceo.getEmail(),
                new MeResponse.DesignationSummary("CEO", "CEO", (short) 100, false),
                new MeResponse.ScopeSummary("ORG", "Organization-wide", ceo.getLocationId(), null),
                "dashboard");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(ceoMe, null, List.of()));

        String createdId = null;
        try {
            AppUserRequest request = new AppUserRequest();
            request.setEmail("First.Last@BridgeLabz.com");
            request.setFullName("Integration Engineer");
            request.setDesignationCode("SE");
            AppUserResponse created = appUserService.createAppUser(request);
            createdId = created.getId();

            assertThat(created.getEmail()).isEqualTo("first.last@bridgelabz.com");

            MeResponse profile = appUserService.authenticateGoogleUser(
                    "FIRST.LAST@bridgelabz.com", "google-sub-tidb-001");

            assertThat(profile.id()).isEqualTo(created.getId());
            assertThat(profile.designation().code()).isEqualTo("SE");
            assertThat(profile.scope().level()).isEqualTo("OWN");

            AppUser persisted = appUserRepository.findById(created.getId()).orElseThrow();
            assertThat(persisted.getGoogleSubject()).isEqualTo("google-sub-tidb-001");
            assertThat(persisted.getLastLoginAt()).isNotNull();

            persisted.setStatus("INACTIVE");
            appUserRepository.save(persisted);

            assertThatThrownBy(() -> appUserService.getActiveUserProfile(created.getId()))
                    .isInstanceOf(DisabledException.class)
                    .hasMessage("You don't have access to LabOne");
        } finally {
            SecurityContextHolder.clearContext();
            if (createdId != null) {
                appUserRepository.deleteById(createdId);
            }
            appUserRepository.deleteById(ceo.getId());
        }
    }
}
