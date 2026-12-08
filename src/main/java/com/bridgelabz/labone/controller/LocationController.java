
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.LocationRequest;
import com.bridgelabz.labone.dto.response.LocationResponse;
import com.bridgelabz.labone.service.LocationService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(AppConstants.LOCATION_API)
public class LocationController {

    private final LocationService locationService;

    public LocationController(LocationService locationService) {
        this.locationService = locationService;
    }

    // Create Location
    @PostMapping
    public ResponseEntity<LocationResponse> createLocation(
            @RequestBody LocationRequest request) {

        LocationResponse response =
                locationService.createLocation(request);

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    // Get Location By ID
    @GetMapping("/{id}")
    public ResponseEntity<LocationResponse> getLocationById(
            @PathVariable String id) {

        LocationResponse response =
                locationService.getLocationById(id);

        return ResponseEntity.ok(response);
    }

    // Get All Locations with Search and Pagination
    @GetMapping
    public ResponseEntity<Page<LocationResponse>> getAllLocations(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id,asc") String[] sort) {

        Sort sorting = Sort.by(
                Sort.Direction.fromString(sort[1]),
                sort[0]
        );

        Pageable pageable = PageRequest.of(page, size, sorting);

        Page<LocationResponse> response =
                locationService.getAllLocations(q, pageable);

        return ResponseEntity.ok(response);
    }

    // Update Location
    @PutMapping("/{id}")
    public ResponseEntity<LocationResponse> updateLocation(
            @PathVariable String id,
            @RequestBody LocationRequest request) {

        LocationResponse response =
                locationService.updateLocation(id, request);

        return ResponseEntity.ok(response);
    }

    // Delete Location
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteLocation(
            @PathVariable String id) {

        locationService.deleteLocation(id);

        return ResponseEntity.noContent().build();
    }
}
