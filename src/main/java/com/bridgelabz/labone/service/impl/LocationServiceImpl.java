package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.LocationRequest;
import com.bridgelabz.labone.dto.response.LocationResponse;
import com.bridgelabz.labone.entity.Location;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.CoeLabRepository;
import com.bridgelabz.labone.repository.LocationRepository;
import com.bridgelabz.labone.constant.AuditConstants;
import com.bridgelabz.labone.service.AuditService;
import com.bridgelabz.labone.service.LocationService;

import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LocationServiceImpl implements LocationService {

    private final LocationRepository locationRepository;
    private final CoeLabRepository coeLabRepository;
    private final AppUserRepository appUserRepository;
    private final AuditService auditService;

    public LocationServiceImpl(
            LocationRepository locationRepository,
            CoeLabRepository coeLabRepository,
            AppUserRepository appUserRepository,
            AuditService auditService) {
        this.locationRepository = locationRepository;
        this.coeLabRepository = coeLabRepository;
        this.appUserRepository = appUserRepository;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public LocationResponse createLocation(LocationRequest request) {
        String code = request.getCode().strip().toUpperCase(Locale.ROOT);
        String name = request.getName().strip();
        String kind = normalizeOptional(request.getKind());

        if (locationRepository.existsByCode(code)) {
            throw new ConflictException("Location code already exists");
        }

        if (locationRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Location name already exists");
        }

        Location location = new Location();
        location.setId(UUID.randomUUID().toString());
        location.setCode(code);
        location.setName(name);
        location.setKind(kind);

        LocationResponse response = convertToResponse(locationRepository.save(location));
        auditService.log(AuditConstants.CREATE, AuditConstants.ENTITY_LOCATION, response.getId(), null,
                "Location created: " + response.getCode(), null, response);
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public LocationResponse getLocationById(String id) {
        Location location = locationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Location", id));
        return convertToResponse(location);
    }

    @Override
    @Transactional(readOnly = true)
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
                .orElseThrow(() -> new ResourceNotFoundException("Location", id));

        String code = request.getCode().strip().toUpperCase(Locale.ROOT);
        String name = request.getName().strip();
        String kind = normalizeOptional(request.getKind());

        if (locationRepository.existsByCodeAndIdNot(code, id)) {
            throw new ConflictException("Location code already exists");
        }

        if (locationRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("Location name already exists");
        }

        LocationResponse before = convertToResponse(location);

        location.setCode(code);
        location.setName(name);
        location.setKind(kind);

        LocationResponse after = convertToResponse(locationRepository.save(location));
        auditService.log(AuditConstants.UPDATE, AuditConstants.ENTITY_LOCATION, id, null,
                "Location updated: " + after.getCode(), before, after);
        return after;
    }

    @Override
    @Transactional
    public void deleteLocation(String id) {
        Location location = locationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Location", id));

        if (appUserRepository.existsByLocationId(id)) {
            throw new ConflictException("Cannot delete location: it is in use by users");
        }

        if (coeLabRepository.existsByLocation_Id(id)) {
            throw new ConflictException("Cannot delete location: it is in use by CoE labs");
        }

        if (locationRepository.countProjectsByLocationId(id) > 0) {
            throw new ConflictException("Cannot delete location: it is in use by projects");
        }

        LocationResponse before = convertToResponse(location);
        locationRepository.delete(location);
        auditService.log(AuditConstants.DELETE, AuditConstants.ENTITY_LOCATION, id, null,
                "Location deleted: " + location.getCode(), before, null);
    }

    private static String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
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
