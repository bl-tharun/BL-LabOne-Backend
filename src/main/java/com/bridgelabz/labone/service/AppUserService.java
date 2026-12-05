
package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;

import java.util.List;

public interface AppUserService {

    AppUserResponse createAppUser(AppUserRequest request);

    List<AppUserResponse> getAllAppUsers();

    AppUserResponse getAppUserById(String id);

    AppUserResponse updateAppUser(String id, AppUserRequest request);

    void deleteAppUser(String id);
}
