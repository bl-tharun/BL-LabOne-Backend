
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.service.AppUserService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(AppConstants.APP_USER_API)
public class AppUserController {

    private final AppUserService appUserService;

    public AppUserController(AppUserService appUserService) {
        this.appUserService = appUserService;
    }

    // Create App User
    @PostMapping
    public ResponseEntity<AppUserResponse> createAppUser(
            @Valid @RequestBody AppUserRequest request) {

        AppUserResponse response =
                appUserService.createAppUser(request);

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    // Get All App Users with Search and Pagination
    @GetMapping
    public ResponseEntity<Page<AppUserResponse>> getAllAppUsers(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id,asc") String[] sort) {

        Sort sorting = Sort.by(
                Sort.Direction.fromString(sort[1]),
                sort[0]
        );

        Pageable pageable = PageRequest.of(page, size, sorting);

        Page<AppUserResponse> response =
                appUserService.getAllAppUsers(q, pageable);

        return ResponseEntity.ok(response);
    }

    // Get App User By ID
    @GetMapping("/{id}")
    public ResponseEntity<AppUserResponse> getAppUserById(
            @PathVariable String id) {

        AppUserResponse response =
                appUserService.getAppUserById(id);

        return ResponseEntity.ok(response);
    }

    // Update App User
    @PutMapping("/{id}")
    public ResponseEntity<AppUserResponse> updateAppUser(
            @PathVariable String id,
            @Valid @RequestBody AppUserRequest request) {

        AppUserResponse response =
                appUserService.updateAppUser(id, request);

        return ResponseEntity.ok(response);
    }

    // Delete App User
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAppUser(
            @PathVariable String id) {

        appUserService.deleteAppUser(id);

        return ResponseEntity.noContent().build();
    }
}
