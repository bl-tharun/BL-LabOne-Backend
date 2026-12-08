package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.MeResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AppUserService {

    AppUserResponse createAppUser(AppUserRequest request);

    /** One page of appusers; q (optional) matches name or email, case-insensitively. */
    Page<AppUserResponse> getAllAppUsers(String q, Pageable pageable);

    AppUserResponse getAppUserById(String id);

    AppUserResponse updateAppUser(String id, AppUserRequest request);

    void deleteAppUser(String id);

    /** Verifies a provisioned, ACTIVE user for Google OIDC sign-in and returns their profile DTO (AUTH-01, AUTH-05). */
    MeResponse authenticateGoogleUser(String email, String googleSubject);

    /** Resolves an ACTIVE user's latest profile and §2 scope per request so promotions/deactivations apply at once. */
    MeResponse getActiveUserProfile(String id);
}
