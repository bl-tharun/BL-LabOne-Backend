
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.LocationRequest;
import com.bridgelabz.labone.dto.response.LocationResponse;
import com.bridgelabz.labone.response.APIResponse;
import com.bridgelabz.labone.service.LocationService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(AppConstants.LOCATION_API)
public class LocationController {

    private final LocationService locationService;

    public LocationController(LocationService locationService) {
        this.locationService = locationService;
    }

    // Create Location
    @PostMapping
    public ResponseEntity<APIResponse<LocationResponse>> createLocation(
            @RequestBody LocationRequest request) {

        LocationResponse response =
                locationService.createLocation(request);

        APIResponse<LocationResponse> apiResponse =
                APIResponse.created("Location created successfully", response);

        return new ResponseEntity<>(apiResponse, HttpStatus.CREATED);
    }

    // Get Location By ID
    @GetMapping("/{id}")
    public ResponseEntity<APIResponse<LocationResponse>> getLocationById(
            @PathVariable String id) {

        LocationResponse response =
                locationService.getLocationById(id);

        APIResponse<LocationResponse> apiResponse =
                APIResponse.ok("Location retrieved successfully", response);

        return ResponseEntity.ok(apiResponse);
    }

    // Get All Locations
    @GetMapping
    public ResponseEntity<APIResponse<List<LocationResponse>>> getAllLocations() {

        List<LocationResponse> response =
                locationService.getAllLocations();

        APIResponse<List<LocationResponse>> apiResponse =
                APIResponse.ok("Locations retrieved successfully", response);

        return ResponseEntity.ok(apiResponse);
    }

    // Update Location
    @PutMapping("/{id}")
    public ResponseEntity<APIResponse<LocationResponse>> updateLocation(
            @PathVariable String id,
            @RequestBody LocationRequest request) {

        LocationResponse response =
                locationService.updateLocation(id, request);

        APIResponse<LocationResponse> apiResponse =
                APIResponse.ok("Location updated successfully", response);

        return ResponseEntity.ok(apiResponse);
    }

    // Delete Location
    @DeleteMapping("/{id}")
    public ResponseEntity<APIResponse<Void>> deleteLocation(
            @PathVariable String id) {

        locationService.deleteLocation(id);

        APIResponse<Void> apiResponse =
                APIResponse.success(
                        HttpStatus.OK.value(),
                        "Location deleted successfully"
                );

        return ResponseEntity.ok(apiResponse);
    }
}
