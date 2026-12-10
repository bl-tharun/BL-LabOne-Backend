package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.LocationRequest;
import com.bridgelabz.labone.dto.response.LocationResponse;
import com.bridgelabz.labone.service.LocationService;
import org.springdoc.core.annotations.ParameterObject;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(AppConstants.LOCATION_API)
public class LocationController {

    private final LocationService locationService;

    public LocationController(LocationService locationService) {
        this.locationService = locationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(AppConstants.HAS_ROLE_LOCATION_ADMIN)
    public LocationResponse createLocation(@Valid @RequestBody LocationRequest request) {
        return locationService.createLocation(request);
    }

    // Paged and searchable (D-39): ?q=&page=0&size=25&sort=name,asc
    @GetMapping
    public PagedModel<LocationResponse> getAllLocations(@RequestParam(required = false) String q, @ParameterObject Pageable pageable) {
        return new PagedModel<>(locationService.getAllLocations(q, pageable));
    }

    @GetMapping("/{id}")
    public LocationResponse getLocationById(@PathVariable String id) {
        return locationService.getLocationById(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize(AppConstants.HAS_ROLE_LOCATION_ADMIN)
    public LocationResponse updateLocation(@PathVariable String id, @Valid @RequestBody LocationRequest request) {
        return locationService.updateLocation(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(AppConstants.HAS_ROLE_LOCATION_ADMIN)
    public void deleteLocation(@PathVariable String id) {
        locationService.deleteLocation(id);
    }
}
