package com.bridgelabz.labone.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.service.AppUserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.DisabledException;

/**
 * Verifies Google user lookup, google_subject binding, and active-status checks on real TiDB (V1 schema).
 */
class AuthIntegrationTest extends IntegrationTest {

    @Autowired
    private AppUserService appUserService;

    @Autowired
    private AppUserRepository appUserRepository;

    @Test
    void authenticatesActiveProvisionedUserAndRejectsDeactivatedUser() {
        AppUser user = new AppUser();
        user.setEmail("integration.engineer@bridgelabz.com");
        user.setFullName("Integration Engineer");
        user.setDesignationCode("SE");
        user.setStatus("ACTIVE");
        AppUser saved = appUserRepository.save(user);

        try {
            AppUser authenticated = appUserService.authenticateGoogleUser(
                    "Integration.Engineer@BridgeLabz.com", "google-sub-tidb-001");

            assertThat(authenticated.getId()).isEqualTo(saved.getId());
            assertThat(authenticated.getGoogleSubject()).isEqualTo("google-sub-tidb-001");
            assertThat(authenticated.getLastLoginAt()).isNotNull();

            authenticated.setStatus("INACTIVE");
            appUserRepository.save(authenticated);

            assertThatThrownBy(() -> appUserService.getActiveUserById(saved.getId()))
                    .isInstanceOf(DisabledException.class);
        } finally {
            appUserRepository.deleteById(saved.getId());
        }
    }
}
