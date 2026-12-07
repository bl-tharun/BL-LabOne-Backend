
package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.LocationRequest;
import com.bridgelabz.labone.dto.response.LocationResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface LocationService {

    LocationResponse createLocation(LocationRequest request);

    LocationResponse getLocationById(String id);

    /** One page of locations; q (optional) matches code or name, case-insensitively. */
    Page<LocationResponse> getAllLocations(String q, Pageable pageable);

    LocationResponse updateLocation(String id, LocationRequest request);

    void deleteLocation(String id);
}
