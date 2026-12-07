
package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.entity.AppUser;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AppUserService {

    AppUserResponse createAppUser(AppUserRequest request);

    /** One page of appusers; q (optional) matches name or email, case-insensitively. */
    Page<AppUserResponse> getAllAppUsers(String q, Pageable pageable);

    AppUserResponse getAppUserById(String id);

    AppUserResponse updateAppUser(String id, AppUserRequest request);

    void deleteAppUser(String id);

    /** Verifies a provisioned, ACTIVE user for Google sign-in and records their subject and login time (AUTH-01, AUTH-05). */
    AppUser authenticateGoogleUser(String email, String googleSubject);

    /** Loads an ACTIVE user by id so deactivated users lose Bearer JWT access immediately (AUTH-05). */
    AppUser getActiveUserById(String id);
}
