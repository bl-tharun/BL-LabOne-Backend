package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.LocationRequest;
import com.bridgelabz.labone.dto.response.LocationResponse;
import com.bridgelabz.labone.entity.Location;
import com.bridgelabz.labone.repository.LocationRepository;
import com.bridgelabz.labone.service.AuditService;
import com.bridgelabz.labone.service.LocationService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.UUID;

@Service
public class LocationServiceImpl implements LocationService {

    private final LocationRepository locationRepository;
    private final AuditService auditService;

    public LocationServiceImpl(LocationRepository locationRepository, AuditService auditService) {
        this.locationRepository = locationRepository;
        this.auditService = auditService;
    }

    @Override
    @Transactional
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

        LocationResponse response = convertToResponse(locationRepository.save(location));
        auditService.log("CREATE", "location", response.getId(), null,
                "Location created: " + response.getCode(), null, response);
        return response;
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
    @Transactional
    public LocationResponse updateLocation(String id, LocationRequest request) {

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

        LocationResponse before = convertToResponse(location);

        location.setCode(request.getCode());
        location.setName(request.getName());
        location.setKind(request.getKind());

        LocationResponse after = convertToResponse(locationRepository.save(location));
        auditService.log("UPDATE", "location", id, null,
                "Location updated: " + after.getCode(), before, after);
        return after;
    }

    @Override
    @Transactional
    public void deleteLocation(String id) {

        Location location = locationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Location not found"));

        LocationResponse before = convertToResponse(location);
        locationRepository.delete(location);
        auditService.log("DELETE", "location", id, null,
                "Location deleted: " + location.getCode(), before, null);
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
