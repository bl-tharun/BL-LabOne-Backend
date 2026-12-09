
package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.LocationRequest;
import com.bridgelabz.labone.dto.response.LocationResponse;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.entity.Location;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.CoeLabRepository;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.repository.LocationRepository;
import com.bridgelabz.labone.service.LocationService;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LocationServiceImpl implements LocationService {

    private static final short DEFAULT_MIN_LOCATION_ADMIN_RANK = 80;

    private final LocationRepository locationRepository;
    private final CoeLabRepository coeLabRepository;
    private final AppUserRepository appUserRepository;
    private final DesignationRepository designationRepository;

    public LocationServiceImpl(
            LocationRepository locationRepository,
            CoeLabRepository coeLabRepository,
            AppUserRepository appUserRepository,
            DesignationRepository designationRepository) {
        this.locationRepository = locationRepository;
        this.coeLabRepository = coeLabRepository;
        this.appUserRepository = appUserRepository;
        this.designationRepository = designationRepository;
    }

    @Override
    @Transactional
    public LocationResponse createLocation(LocationRequest request) {
        String code = request.getCode().strip();
        String name = request.getName().strip();
        String kind = normalizeOptional(request.getKind());

        if (locationRepository.existsByCodeIgnoreCase(code)) {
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

        Location savedLocation = locationRepository.save(location);
        return convertToResponse(savedLocation);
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

        String code = request.getCode().strip();
        String name = request.getName().strip();
        String kind = normalizeOptional(request.getKind());

        if (locationRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw new ConflictException("Location code already exists");
        }

        if (locationRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("Location name already exists");
        }

        location.setCode(code);
        location.setName(name);
        location.setKind(kind);

        Location updatedLocation = locationRepository.save(location);
        return convertToResponse(updatedLocation);
    }

    @Override
    @Transactional
    public void deleteLocation(String id) {
        verifyDeleteAuthorizationAndRank();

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

        locationRepository.delete(location);
    }

    private void verifyDeleteAuthorizationAndRank() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return;
        }

        if (auth.getPrincipal() instanceof MeResponse caller) {
            String roleCode = caller.designation() != null ? caller.designation().code() : null;
            if (!AppConstants.ROLE_CEO.equalsIgnoreCase(roleCode) && !AppConstants.ROLE_COO.equalsIgnoreCase(roleCode)) {
                throw new AccessDeniedException("Only CEO or COO can delete locations");
            }
            short minRank = designationRepository.findById(AppConstants.ROLE_COO)
                    .map(Designation::getRank)
                    .orElse(DEFAULT_MIN_LOCATION_ADMIN_RANK);
            if (caller.designation().rank() < minRank) {
                throw new BusinessRuleException("Caller designation rank is insufficient to delete locations");
            }
            return;
        }

        boolean permitted = auth.getAuthorities().stream()
                .anyMatch(a -> ("ROLE_" + AppConstants.ROLE_CEO).equals(a.getAuthority())
                        || ("ROLE_" + AppConstants.ROLE_COO).equals(a.getAuthority()));
        if (!permitted) {
            throw new AccessDeniedException("Only CEO or COO can delete locations");
        }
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
