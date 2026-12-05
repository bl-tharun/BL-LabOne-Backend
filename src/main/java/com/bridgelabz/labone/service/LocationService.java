
package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.LocationRequest;
import com.bridgelabz.labone.dto.response.LocationResponse;

import java.util.List;

public interface LocationService {

    LocationResponse createLocation(LocationRequest request);

    LocationResponse getLocationById(String id);

    List<LocationResponse> getAllLocations();

    LocationResponse updateLocation(String id, LocationRequest request);

    void deleteLocation(String id);
}
