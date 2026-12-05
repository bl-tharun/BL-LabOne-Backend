
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.response.APIResponse;
import com.bridgelabz.labone.service.AppUserService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(AppConstants.APP_USER_API)
public class AppUserController {

    private final AppUserService appUserService;

    public AppUserController(AppUserService appUserService) {
        this.appUserService = appUserService;
    }

    // Create App User
    @PostMapping
    public ResponseEntity<APIResponse<AppUserResponse>> createAppUser(
            @Valid @RequestBody AppUserRequest request) {

        AppUserResponse response =
                appUserService.createAppUser(request);

        APIResponse<AppUserResponse> apiResponse =
                APIResponse.created("App user created successfully", response);

        return new ResponseEntity<>(apiResponse, HttpStatus.CREATED);
    }

    // Get All App Users
    @GetMapping
    public ResponseEntity<APIResponse<List<AppUserResponse>>> getAllAppUsers() {

        List<AppUserResponse> response =
                appUserService.getAllAppUsers();

        APIResponse<List<AppUserResponse>> apiResponse =
                APIResponse.ok("App users retrieved successfully", response);

        return ResponseEntity.ok(apiResponse);
    }

    // Get App User By ID
    @GetMapping("/{id}")
    public ResponseEntity<APIResponse<AppUserResponse>> getAppUserById(
            @PathVariable String id) {

        AppUserResponse response =
                appUserService.getAppUserById(id);

        APIResponse<AppUserResponse> apiResponse =
                APIResponse.ok("App user retrieved successfully", response);

        return ResponseEntity.ok(apiResponse);
    }

    // Update App User
    @PutMapping("/{id}")
    public ResponseEntity<APIResponse<AppUserResponse>> updateAppUser(
            @PathVariable String id,
            @Valid @RequestBody AppUserRequest request) {

        AppUserResponse response =
                appUserService.updateAppUser(id, request);

        APIResponse<AppUserResponse> apiResponse =
                APIResponse.ok("App user updated successfully", response);

        return ResponseEntity.ok(apiResponse);
    }

    // Delete App User
    @DeleteMapping("/{id}")
    public ResponseEntity<APIResponse<Void>> deleteAppUser(
            @PathVariable String id) {

        appUserService.deleteAppUser(id);

        APIResponse<Void> apiResponse =
                APIResponse.success(
                        HttpStatus.OK.value(),
                        "App user deleted successfully"
                );

        return ResponseEntity.ok(apiResponse);
    }
}
