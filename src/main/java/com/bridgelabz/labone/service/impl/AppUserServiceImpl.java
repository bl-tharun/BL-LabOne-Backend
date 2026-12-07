
package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.service.AppUserService;

import java.time.Instant;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Service
public class AppUserServiceImpl implements AppUserService {

    private static final String STATUS_ACTIVE = "ACTIVE";

    private final AppUserRepository appUserRepository;

    public AppUserServiceImpl(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    // Create App User
    @Override
    public AppUserResponse createAppUser(AppUserRequest request) {

        if (appUserRepository.existsByEmail(request.getEmail())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already exists"
            );
        }

        AppUser appUser = new AppUser();

        appUser.setEmail(request.getEmail());
        appUser.setFullName(request.getFullName());
        appUser.setDesignationCode(request.getDesignationCode());
        appUser.setLocationId(request.getLocationId());
        appUser.setCoeLabId(request.getCoeLabId());
        appUser.setBaseCode(request.getBaseCode());
        appUser.setManagerId(request.getManagerId());

        AppUser savedAppUser = appUserRepository.save(appUser);

        return convertToResponse(savedAppUser);
    }

    // Get All App Users
    @Override
    public Page<AppUserResponse> getAllAppUsers(String q, Pageable pageable) {

        Page<AppUser> page = (q == null || q.isBlank())
                ? appUserRepository.findAll(pageable)
                : appUserRepository.findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase(q.strip(), q.strip(), pageable);

        return page.map(this::convertToResponse);
    }

    // Get App User By ID
    @Override
    public AppUserResponse getAppUserById(String id) {

        AppUser appUser = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "App user not found with ID: " + id
                ));

        return convertToResponse(appUser);
    }

    // Update App User
    @Override
    public AppUserResponse updateAppUser(String id, AppUserRequest request) {

        AppUser appUser = appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "App user not found with ID: " + id
                ));

        if (appUserRepository.existsByEmailAndIdNot(
                request.getEmail(), id)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already exists"
            );
        }

        appUser.setEmail(request.getEmail());
        appUser.setFullName(request.getFullName());
        appUser.setDesignationCode(request.getDesignationCode());
        appUser.setLocationId(request.getLocationId());
        appUser.setCoeLabId(request.getCoeLabId());
        appUser.setBaseCode(request.getBaseCode());
        appUser.setManagerId(request.getManagerId());

        AppUser updatedAppUser = appUserRepository.save(appUser);

        return convertToResponse(updatedAppUser);
    }

    // Delete App User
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
    public AppUser authenticateGoogleUser(String email, String googleSubject) {
        if (email == null || email.isBlank() || googleSubject == null || googleSubject.isBlank()) {
            throw new BadCredentialsException("Google account email and subject are required");
        }
        // V1 schema uses utf8mb4_bin collation, so emails are normalized to lower-case before lookup.
        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);
        AppUser user = appUserRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new BadCredentialsException("User account is not provisioned"));

        if (!STATUS_ACTIVE.equalsIgnoreCase(user.getStatus())) {
            throw new DisabledException("User account is deactivated");
        }
        // Prevent account takeover if a different Google subject ever attempts to claim the same email.
        if (user.getGoogleSubject() != null && !user.getGoogleSubject().equals(googleSubject)) {
            throw new BadCredentialsException("Google account does not match provisioned identity");
        }
        user.setGoogleSubject(googleSubject);
        user.setLastLoginAt(Instant.now());
        return appUserRepository.save(user);
    }

    @Override
    @Transactional(readOnly = true)
    public AppUser getActiveUserById(String id) {
        AppUser user = appUserRepository.findById(id)
                .orElseThrow(() -> new BadCredentialsException("User account is not provisioned"));
        if (!STATUS_ACTIVE.equalsIgnoreCase(user.getStatus())) {
            throw new DisabledException("User account is deactivated");
        }
        return user;
    }

    // Convert Entity to Response DTO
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
