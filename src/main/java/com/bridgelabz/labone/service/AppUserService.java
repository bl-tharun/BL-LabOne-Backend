package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.request.UserSkillRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.MeResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface AppUserService {

    AppUserResponse createAppUser(AppUserRequest request);

    Page<AppUserResponse> getAllAppUsers(String q, String locationId, String coeLabId,
                                        String designationCode, String status, String skill,
                                        Pageable pageable);

    AppUserResponse getAppUserById(String id);

    AppUserResponse updateAppUser(String id, AppUserRequest request);

    AppUserResponse updateStatus(String id, String status);

    AppUserResponse updateSkills(String id, List<UserSkillRequest> skills);

    void deleteAppUser(String id);

    /** Verifies a provisioned, ACTIVE user for Google OIDC sign-in and returns their profile DTO (AUTH-01, AUTH-05). */
    MeResponse authenticateGoogleUser(String email, String googleSubject);

    /** Resolves an ACTIVE user's latest profile and §2 scope per request so promotions/deactivations apply at once. */
    MeResponse getActiveUserProfile(String id);

    /** Profile of an active user for the test sign-in endpoint; writes a DEV_SIGN_IN audit row (D-49). */
    MeResponse devSignIn(String email);
}
