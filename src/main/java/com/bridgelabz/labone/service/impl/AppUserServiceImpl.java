package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.service.AppUserService;
import com.bridgelabz.labone.service.DesignationService;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AppUserServiceImpl implements AppUserService {

    private static final Logger log = LoggerFactory.getLogger(AppUserServiceImpl.class);
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String GENERIC_ACCESS_DENIED = "You don't have access to LabOne";

    private final AppUserRepository appUserRepository;
    private final DesignationService designationService;
    private final Clock clock;

    public AppUserServiceImpl(
            AppUserRepository appUserRepository,
            DesignationService designationService,
            Clock clock) {
        this.appUserRepository = appUserRepository;
        this.designationService = designationService;
        this.clock = clock;
    }

    @Override
    public AppUserResponse createAppUser(AppUserRequest request) {
        String normalizedEmail = normalizeEmail(request.getEmail());

        if (appUserRepository.existsByEmail(normalizedEmail)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already exists"
            );
        }

        AppUser appUser = new AppUser();

        appUser.setEmail(normalizedEmail);
        appUser.setFullName(request.getFullName());
        appUser.setDesignationCode(request.getDesignationCode());
        appUser.setLocationId(request.getLocationId());
        appUser.setCoeLabId(request.getCoeLabId());
        appUser.setBaseCode(request.getBaseCode());
        appUser.setManagerId(request.getManagerId());

        AppUser savedAppUser = appUserRepository.save(appUser);

        return convertToResponse(savedAppUser);
    }

    @Override
    public Page<AppUserResponse> getAllAppUsers(String q, Pageable pageable) {

        Page<AppUser> page = (q == null || q.isBlank())
                ? appUserRepository.findAll(pageable)
                : appUserRepository.findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase(q.strip(), q.strip(), pageable);

        return page.map(this::convertToResponse);
    }

    @Override
    public AppUserResponse getAppUserById(String id) {

        AppUser appUser = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "App user not found with ID: " + id
                ));

        return convertToResponse(appUser);
    }

    @Override
    public AppUserResponse updateAppUser(String id, AppUserRequest request) {

        AppUser appUser = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "App user not found with ID: " + id
                ));

        String normalizedEmail = normalizeEmail(request.getEmail());
        if (appUserRepository.existsByEmailAndIdNot(normalizedEmail, id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already exists"
            );
        }

        appUser.setEmail(normalizedEmail);
        appUser.setFullName(request.getFullName());
        appUser.setDesignationCode(request.getDesignationCode());
        appUser.setLocationId(request.getLocationId());
        appUser.setCoeLabId(request.getCoeLabId());
        appUser.setBaseCode(request.getBaseCode());
        appUser.setManagerId(request.getManagerId());

        AppUser updatedAppUser = appUserRepository.save(appUser);

        return convertToResponse(updatedAppUser);
    }

    @Override
    public void deleteAppUser(String id) {

        AppUser appUser = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "App user not found with ID: " + id
                ));

        appUserRepository.delete(appUser);
    }

    @Override
    @Transactional
    public MeResponse authenticateGoogleUser(String email, String googleSubject) {
        if (email == null || email.isBlank() || googleSubject == null || googleSubject.isBlank()) {
            log.warn("Google sign-in rejected: missing email or subject claim");
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }

        String normalizedEmail = normalizeEmail(email);
        AppUser user = appUserRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> {
                    log.warn("Google sign-in rejected: unprovisioned account email={}", normalizedEmail);
                    return new BadCredentialsException(GENERIC_ACCESS_DENIED);
                });

        if (!STATUS_ACTIVE.equalsIgnoreCase(user.getStatus())) {
            log.warn("Google sign-in rejected: inactive user id={}", user.getId());
            throw new DisabledException(GENERIC_ACCESS_DENIED);
        }

        // Prevent another Google identity from claiming an already-bound provisioned user.
        if (user.getGoogleSubject() != null && !user.getGoogleSubject().equals(googleSubject)) {
            log.warn("Google sign-in rejected: subject mismatch for user id={}", user.getId());
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }

        if (user.getGoogleSubject() == null) {
            // TODO(BLO-20): emit an audit_log entry when google_subject is first bound (NFR-06).
            user.setGoogleSubject(googleSubject);
        }
        user.setLastLoginAt(Instant.now(clock));
        AppUser savedUser = appUserRepository.save(user);
        return toMeResponse(savedUser);
    }

    @Override
    @Transactional(readOnly = true)
    public MeResponse getActiveUserProfile(String id) {
        AppUser user = appUserRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Session rejected: missing user id={}", id);
                    return new BadCredentialsException(GENERIC_ACCESS_DENIED);
                });
        if (!STATUS_ACTIVE.equalsIgnoreCase(user.getStatus())) {
            log.warn("Session rejected: deactivated user id={}", id);
            throw new DisabledException(GENERIC_ACCESS_DENIED);
        }
        return toMeResponse(user);
    }

    private MeResponse toMeResponse(AppUser user) {
        DesignationResponse designation;
        try {
            designation = designationService.getDesignationByCode(user.getDesignationCode());
        } catch (ResponseStatusException ex) {
            log.error("Auth rejected: designation lookup failed for user id={} designationCode={}",
                    user.getId(), user.getDesignationCode(), ex);
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }
        MeResponse.ScopeSummary scope = resolveScope(designation.getCode(), user.getLocationId(), user.getCoeLabId());
        return new MeResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                new MeResponse.DesignationSummary(
                        designation.getCode(),
                        designation.getName(),
                        designation.getRank(),
                        Boolean.TRUE.equals(designation.getLogsTime())
                ),
                scope,
                designation.getHomeView()
        );
    }

    // Matches requirements §2 role scope definitions; query enforcement lives in ScopeService (BLO-10).
    private static MeResponse.ScopeSummary resolveScope(String designationCode, String locationId, String coeLabId) {
        if (designationCode == null) {
            return new MeResponse.ScopeSummary("OWN", "Their own work", locationId, coeLabId);
        }
        return switch (designationCode.toUpperCase(Locale.ROOT)) {
            case "CEO" -> new MeResponse.ScopeSummary(
                    "ORG", "Whole org, all locations; system admin", locationId, coeLabId);
            case "COO" -> new MeResponse.ScopeSummary(
                    "ORG_BY_LOCATION", "Whole org, by location", locationId, coeLabId);
            case "CTO" -> new MeResponse.ScopeSummary(
                    "BELOW_CTO", "Everyone ranked below CTO", locationId, coeLabId);
            case "COE_HEAD", "ASST_PRACTICE_HEAD" -> new MeResponse.ScopeSummary(
                    "COE_LAB_AND_REPORTING_LINE", "Their CoE lab + their reporting line", locationId, coeLabId);
            case "ENG_LEAD" -> new MeResponse.ScopeSummary(
                    "REPORTING_LINE", "Their reporting line", locationId, coeLabId);
            case "MODULE_LEAD" -> new MeResponse.ScopeSummary(
                    "TEAM_AND_LED_PROJECTS", "Their team + members of projects they lead", locationId, coeLabId);
            default -> new MeResponse.ScopeSummary(
                    "OWN", "Their own work", locationId, coeLabId);
        };
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }

    private AppUserResponse convertToResponse(AppUser appUser) {

        AppUserResponse response = new AppUserResponse();

        response.setId(appUser.getId());
        response.setEmail(appUser.getEmail());
        response.setFullName(appUser.getFullName());
        response.setDesignationCode(appUser.getDesignationCode());
        response.setLocationId(appUser.getLocationId());
        response.setCoeLabId(appUser.getCoeLabId());
        response.setBaseCode(appUser.getBaseCode());
        response.setManagerId(appUser.getManagerId());

        return response;
    }
}
