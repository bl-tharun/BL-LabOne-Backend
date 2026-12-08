
package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.request.UserSkillRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;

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
}
