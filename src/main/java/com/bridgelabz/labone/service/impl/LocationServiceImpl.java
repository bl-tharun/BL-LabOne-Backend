
package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.LocationRequest;
import com.bridgelabz.labone.dto.response.LocationResponse;
import com.bridgelabz.labone.entity.Location;
import com.bridgelabz.labone.repository.LocationRepository;
import com.bridgelabz.labone.service.LocationService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.UUID;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.CoeLabRepository;

@Service
public class LocationServiceImpl implements LocationService {

    private final LocationRepository locationRepository;

    private final AppUserRepository appUserRepository;
    private final CoeLabRepository coeLabRepository;

    public LocationServiceImpl(LocationRepository locationRepository, AppUserRepository appUserRepository, CoeLabRepository coeLabRepository) {
        this.locationRepository = locationRepository;
        this.appUserRepository = appUserRepository;
        this.coeLabRepository = coeLabRepository;
    }

    @Override
    public LocationResponse createLocation(LocationRequest request) {

        if (locationRepository.existsByCode(request.getCode())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Location code already exists");
        }

        if (locationRepository.existsByName(request.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Location name already exists");
        }

        Location location = new Location();

        location.setId(UUID.randomUUID().toString());
        location.setCode(request.getCode());
        location.setName(request.getName());
        location.setKind(request.getKind());

        Location savedLocation = locationRepository.save(location);

        return convertToResponse(savedLocation);
    }

    @Override
    public LocationResponse getLocationById(String id) {

        Location location = locationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Location not found"));

        return convertToResponse(location);
    }

    @Override
    public Page<LocationResponse> getAllLocations(String q, Pageable pageable) {

        Page<Location> page = (q == null || q.isBlank())
                ? locationRepository.findAll(pageable)
                : locationRepository.findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase(q.strip(), q.strip(), pageable);

        return page.map(this::convertToResponse);
    }

    @Override
    public LocationResponse updateLocation(String id,
                                           LocationRequest request) {

        Location location = locationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Location not found"));

        if (!location.getCode().equals(request.getCode())
                && locationRepository.existsByCode(request.getCode())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Location code already exists");
        }

        if (!location.getName().equals(request.getName())
                && locationRepository.existsByName(request.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Location name already exists");
        }

        location.setCode(request.getCode());
        location.setName(request.getName());
        location.setKind(request.getKind());

        Location updatedLocation = locationRepository.save(location);

        return convertToResponse(updatedLocation);
    }

    @Override
    @Transactional
    public void deleteLocation(String id) {

        Location location = locationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Location not found with ID: " + id
                ));

        // Check whether any employee is using this location
        if (appUserRepository.existsByLocationId(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete location because employees are assigned to it"
            );
        }

        // Check whether any CoE Lab is using this location
        if (coeLabRepository.existsByLocation_Id(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete location because CoE Labs are assigned to it"
            );
        }

        locationRepository.delete(location);
    }

    private LocationResponse convertToResponse(Location location) {

        return new LocationResponse(
                location.getId(),
                location.getCode(),
                location.getName(),
                location.getKind(),
                location.getCreatedAt(),
                location.getUpdatedAt()
        );
    }
}
