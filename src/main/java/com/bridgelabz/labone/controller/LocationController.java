package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.LocationRequest;
import com.bridgelabz.labone.dto.response.LocationResponse;
import com.bridgelabz.labone.service.LocationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Locations", description = "Office and remote locations")
@RestController
@RequestMapping(AppConstants.LOCATION_API)
public class LocationController {

    private final LocationService locationService;

    public LocationController(LocationService locationService) {
        this.locationService = locationService;
    }

    @Operation(summary = "Create a location")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(AppConstants.HAS_ROLE_LOCATION_ADMIN)
    public LocationResponse createLocation(@Valid @RequestBody LocationRequest request) {
        return locationService.createLocation(request);
    }

    @Operation(summary = "List locations with optional search and pagination")
    @GetMapping
    public PagedModel<LocationResponse> getAllLocations(@RequestParam(required = false) String q, @ParameterObject Pageable pageable) {
        return new PagedModel<>(locationService.getAllLocations(q, pageable));
    }

    @Operation(summary = "Get a location by ID")
    @GetMapping("/{id}")
    public LocationResponse getLocationById(@PathVariable String id) {
        return locationService.getLocationById(id);
    }

    @Operation(summary = "Update a location")
    @PutMapping("/{id}")
    @PreAuthorize(AppConstants.HAS_ROLE_LOCATION_ADMIN)
    public LocationResponse updateLocation(@PathVariable String id, @Valid @RequestBody LocationRequest request) {
        return locationService.updateLocation(id, request);
    }

    @Operation(summary = "Delete a location")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(AppConstants.HAS_ROLE_LOCATION_ADMIN)
    public void deleteLocation(@PathVariable String id) {
        locationService.deleteLocation(id);
    }
}
