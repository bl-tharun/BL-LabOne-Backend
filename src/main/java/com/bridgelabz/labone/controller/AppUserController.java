package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.request.UserSkillRequest;
import com.bridgelabz.labone.dto.request.UserStatusRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.service.AppUserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Users", description = "People API — manage app users, their skills and status")
@RestController
@RequestMapping(AppConstants.APP_USER_API)
public class AppUserController {

    private final AppUserService appUserService;

    public AppUserController(AppUserService appUserService) {
        this.appUserService = appUserService;
    }

    @Operation(summary = "Create a new user")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppUserResponse createAppUser(@Valid @RequestBody AppUserRequest request) {
        return appUserService.createAppUser(request);
    }

    @Operation(summary = "List users with optional filters and pagination")
    @GetMapping
    public PagedModel<AppUserResponse> getAllAppUsers(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String locationId,
            @RequestParam(required = false) String coeLabId,
            @RequestParam(required = false) String designationCode,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String skill,
            @ParameterObject Pageable pageable) {
        return new PagedModel<>(appUserService.getAllAppUsers(q, locationId, coeLabId, designationCode, status, skill, pageable));
    }

    @Operation(summary = "Get a user by ID")
    @GetMapping("/{id}")
    public AppUserResponse getAppUserById(@PathVariable String id) {
        return appUserService.getAppUserById(id);
    }

    @Operation(summary = "Update a user's profile")
    @PutMapping("/{id}")
    public AppUserResponse updateAppUser(@PathVariable String id, @Valid @RequestBody AppUserRequest request) {
        return appUserService.updateAppUser(id, request);
    }

    @Operation(summary = "Change a user's active/inactive status")
    @PatchMapping("/{id}/status")
    public AppUserResponse updateStatus(@PathVariable String id, @Valid @RequestBody UserStatusRequest request) {
        return appUserService.updateStatus(id, request.getStatus());
    }

    @Operation(summary = "Replace a user's full skill list")
    @PutMapping("/{id}/skills")
    public AppUserResponse updateSkills(@PathVariable String id,
                                        @Valid @RequestBody List<@Valid UserSkillRequest> skills) {
        return appUserService.updateSkills(id, skills);
    }

    @Operation(summary = "Delete a user")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAppUser(@PathVariable String id) {
        appUserService.deleteAppUser(id);
    }
}
