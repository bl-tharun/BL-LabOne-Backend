
package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.service.AppUserService;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class AppUserServiceImpl implements AppUserService {

    private final AppUserRepository appUserRepository;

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
    @Transactional(readOnly = true)
    public Page<AppUserResponse> getAllAppUsers(
            String q,
            Pageable pageable) {

        Page<AppUser> page;

        if (q == null || q.isBlank()) {
            page = appUserRepository.findAll(pageable);
        } else {
            String search = q.strip();

            page = appUserRepository
                    .findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
                            search,
                            search,
                            pageable
                    );
        }

        return page.map(this::convertToResponse);
    }

    // Get App User By ID
    @Override
    @Transactional(readOnly = true)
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
    public AppUserResponse updateAppUser(
            String id,
            AppUserRequest request) {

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
