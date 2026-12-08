
package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AppUserService {

    AppUserResponse createAppUser(AppUserRequest request);

    /**
     * Returns one page of app users.
     * Optional q matches full name or email, case-insensitively.
     */
    Page<AppUserResponse> getAllAppUsers(String q, Pageable pageable);

    AppUserResponse getAppUserById(String id);

    AppUserResponse updateAppUser(String id, AppUserRequest request);

    void deleteAppUser(String id);
}
