package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.request.UserSkillRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.service.AppUserService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(AppConstants.APP_USER_API)
public class AppUserController {

    private final AppUserService appUserService;

    public AppUserController(AppUserService appUserService) {
        this.appUserService = appUserService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppUserResponse createAppUser(@Valid @RequestBody AppUserRequest request) {
        return appUserService.createAppUser(request);
    }

    @GetMapping
    public PagedModel<AppUserResponse> getAllAppUsers(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String locationId,
            @RequestParam(required = false) String coeLabId,
            @RequestParam(required = false) String designationCode,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String skill,
            Pageable pageable) {
        return new PagedModel<>(appUserService.getAllAppUsers(q, locationId, coeLabId, designationCode, status, skill, pageable));
    }

    @GetMapping("/{id}")
    public AppUserResponse getAppUserById(@PathVariable String id) {
        return appUserService.getAppUserById(id);
    }

    @PutMapping("/{id}")
    public AppUserResponse updateAppUser(@PathVariable String id, @Valid @RequestBody AppUserRequest request) {
        return appUserService.updateAppUser(id, request);
    }

    @PatchMapping("/{id}/status")
    public AppUserResponse updateStatus(@PathVariable String id, @RequestBody Map<String, String> body) {
        String status = body.get("status");
        if (status == null || (!status.equals("ACTIVE") && !status.equals("INACTIVE"))) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "status must be ACTIVE or INACTIVE");
        }
        return appUserService.updateStatus(id, status);
    }

    @PutMapping("/{id}/skills")
    public AppUserResponse updateSkills(@PathVariable String id,
                                        @Valid @RequestBody List<@Valid UserSkillRequest> skills) {
        return appUserService.updateSkills(id, skills);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAppUser(@PathVariable String id) {
        appUserService.deleteAppUser(id);
    }
}
