package com.bridgelabz.labone.security;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.service.AppUserService;

/**
 * Verifies mixed-case email creation, Google sign-in, google_subject binding,
 * and active-status checks on TiDB.
 */
class AuthIntegrationTest extends IntegrationTest {

    @Autowired
    private AppUserService appUserService;

    @Autowired
    private AppUserRepository appUserRepository;

    @Test
    void createsMixedCaseUserAuthenticatesLowercaseAndRejectsDeactivatedUser() {
        String ceoId = authenticateAsCeo();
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
            appUserRepository.deleteById(ceoId);
        }
    }

    @Test
    void concurrentFirstLoginCannotBindDifferentGoogleSubjects() throws Exception {
        String ceoId = authenticateAsCeo();
        String createdId = null;
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            AppUserRequest request = new AppUserRequest();
            request.setEmail("Concurrent.Auth." + UUID.randomUUID() + "@BridgeLabz.com");
            request.setFullName("Concurrent Auth User");
            request.setDesignationCode("SE");
            AppUserResponse created = appUserService.createAppUser(request);
            createdId = created.getId();

            CountDownLatch readyLatch = new CountDownLatch(2);
            CountDownLatch startLatch = new CountDownLatch(1);

            Future<AttemptResult> first = executor.submit(()
                    -> attemptGoogleLogin(created.getEmail(), "google-sub-race-1", readyLatch, startLatch));
            Future<AttemptResult> second = executor.submit(()
                    -> attemptGoogleLogin(created.getEmail(), "google-sub-race-2", readyLatch, startLatch));

            assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
            startLatch.countDown();

            List<AttemptResult> results = List.of(
                    first.get(15, TimeUnit.SECONDS),
                    second.get(15, TimeUnit.SECONDS)
            );

            List<AttemptResult> successes = results.stream().filter(r -> r.profile() != null).toList();
            List<AttemptResult> failures = results.stream().filter(r -> r.error() != null).toList();

            assertThat(successes).hasSize(1);
            assertThat(failures).hasSize(1);
            assertThat(successes.get(0).profile().id()).isEqualTo(created.getId());
            assertThat(failures.get(0).error())
                    .isInstanceOf(BadCredentialsException.class)
                    .hasMessage("You don't have access to LabOne");

            AppUser persisted = appUserRepository.findById(created.getId()).orElseThrow();
            assertThat(persisted.getGoogleSubject()).isEqualTo(successes.get(0).subject());
        } finally {
            executor.shutdownNow();
            SecurityContextHolder.clearContext();
            if (createdId != null) {
                appUserRepository.deleteById(createdId);
            }
            appUserRepository.deleteById(ceoId);
        }
    }

    @Test
    void concurrentFirstLoginWithSameGoogleSubjectBothSucceed() throws Exception {
        String ceoId = authenticateAsCeo();
        String createdId = null;
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            AppUserRequest request = new AppUserRequest();
            request.setEmail("Concurrent.Same." + UUID.randomUUID() + "@BridgeLabz.com");
            request.setFullName("Concurrent Same Subject User");
            request.setDesignationCode("SE");
            AppUserResponse created = appUserService.createAppUser(request);
            createdId = created.getId();

            CountDownLatch readyLatch = new CountDownLatch(2);
            CountDownLatch startLatch = new CountDownLatch(1);

            Future<AttemptResult> first = executor.submit(()
                    -> attemptGoogleLogin(created.getEmail(), "google-sub-same-race", readyLatch, startLatch));
            Future<AttemptResult> second = executor.submit(()
                    -> attemptGoogleLogin(created.getEmail(), "google-sub-same-race", readyLatch, startLatch));

            assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
            startLatch.countDown();

            List<AttemptResult> results = List.of(
                    first.get(15, TimeUnit.SECONDS),
                    second.get(15, TimeUnit.SECONDS)
            );

            assertThat(results).allSatisfy(result -> {
                assertThat(result.profile()).isNotNull();
                assertThat(result.error()).isNull();
                assertThat(result.profile().id()).isEqualTo(created.getId());
            });

            AppUser persisted = appUserRepository.findById(created.getId()).orElseThrow();
            assertThat(persisted.getGoogleSubject()).isEqualTo("google-sub-same-race");
        } finally {
            executor.shutdownNow();
            SecurityContextHolder.clearContext();
            if (createdId != null) {
                appUserRepository.deleteById(createdId);
            }
            appUserRepository.deleteById(ceoId);
        }
    }

    private String authenticateAsCeo() {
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
        return ceo.getId();
    }

    private AttemptResult attemptGoogleLogin(
            String email, String subject, CountDownLatch readyLatch, CountDownLatch startLatch) {
        readyLatch.countDown();
        try {
            startLatch.await();
            MeResponse profile = appUserService.authenticateGoogleUser(email, subject);
            return new AttemptResult(subject, profile, null);
        } catch (Throwable ex) {
            return new AttemptResult(subject, null, ex);
        }
    }

    private record AttemptResult(String subject, MeResponse profile, Throwable error) {

    }
}
