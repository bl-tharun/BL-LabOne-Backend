package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.service.AppUserService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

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

    // Paged and searchable (D-39): ?q=&page=0&size=25&sort=name,asc
    @GetMapping
    public PagedModel<AppUserResponse> getAllAppUsers(@RequestParam(required = false) String q, Pageable pageable) {
        return new PagedModel<>(appUserService.getAllAppUsers(q, pageable));
    }

    @GetMapping("/{id}")
    public AppUserResponse getAppUserById(@PathVariable String id) {
        return appUserService.getAppUserById(id);
    }

    @PutMapping("/{id}")
    public AppUserResponse updateAppUser(@PathVariable String id, @Valid @RequestBody AppUserRequest request) {
        return appUserService.updateAppUser(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAppUser(@PathVariable String id) {
        appUserService.deleteAppUser(id);
    }
}
