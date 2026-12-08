
package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.response.CoeLabResponse;

import com.bridgelabz.labone.entity.CoeLab;
import com.bridgelabz.labone.entity.Location;
import com.bridgelabz.labone.entity.AppUser;

import com.bridgelabz.labone.repository.CoeLabRepository;
import com.bridgelabz.labone.repository.LocationRepository;
import com.bridgelabz.labone.repository.AppUserRepository;

import com.bridgelabz.labone.service.CoeLabService;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.bridgelabz.labone.repository.ProjectRepository;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class CoeLabServiceImpl implements CoeLabService {

    private final CoeLabRepository coeLabRepository;

    private final LocationRepository locationRepository;

    private final AppUserRepository appUserRepository;
    private final ProjectRepository projectRepository;
    // Create CoE Lab
    @Override
    public CoeLabResponse createCoeLab(CoeLabRequest request) {

        if (coeLabRepository.existsByCode(request.getCode())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "CoE Lab code already exists"
            );
        }

        if (coeLabRepository.existsByName(request.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "CoE Lab name already exists"
            );
        }

        Location location = locationRepository.findById(
                        request.getLocationId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Location not found"
                ));

        AppUser headUser = getHeadUser(request.getHeadUserId());

        CoeLab coeLab = new CoeLab();

        coeLab.setId(UUID.randomUUID().toString());
        coeLab.setCode(request.getCode());
        coeLab.setName(request.getName());
        coeLab.setUniversity(request.getUniversity());
        coeLab.setLocation(location);
        coeLab.setHeadUser(headUser);

        CoeLab savedCoeLab = coeLabRepository.save(coeLab);

        return convertToResponse(savedCoeLab);
    }

    // Get CoE Lab By ID
    @Override
    @Transactional(readOnly = true)
    public CoeLabResponse getCoeLabById(String id) {

        CoeLab coeLab = coeLabRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "CoE Lab not found"
                ));

        return convertToResponse(coeLab);
    }

    // Get All CoE Labs with Search and Pagination
    @Override
    @Transactional(readOnly = true)
    public Page<CoeLabResponse> getAllCoeLabs(
            String q,
            Pageable pageable) {

        Page<CoeLab> page;

        if (q == null || q.isBlank()) {
            page = coeLabRepository.findAll(pageable);
        } else {
            String search = q.strip();

            page = coeLabRepository
                    .findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase(
                            search,
                            search,
                            pageable
                    );
        }

        return page.map(this::convertToResponse);
    }

    // Update CoE Lab
    @Override
    public CoeLabResponse updateCoeLab(
            String id,
            CoeLabRequest request) {

        CoeLab coeLab = coeLabRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "CoE Lab not found"
                ));

        if (!coeLab.getCode().equals(request.getCode())
                && coeLabRepository.existsByCode(request.getCode())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "CoE Lab code already exists"
            );
        }

        if (!coeLab.getName().equals(request.getName())
                && coeLabRepository.existsByName(request.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "CoE Lab name already exists"
            );
        }

        Location location = locationRepository.findById(
                        request.getLocationId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Location not found"
                ));

        AppUser headUser = getHeadUser(request.getHeadUserId());

        coeLab.setCode(request.getCode());
        coeLab.setName(request.getName());
        coeLab.setUniversity(request.getUniversity());
        coeLab.setLocation(location);
        coeLab.setHeadUser(headUser);

        CoeLab updatedCoeLab = coeLabRepository.save(coeLab);

        return convertToResponse(updatedCoeLab);
    }

    // Delete CoE Lab

    @Override
    public void deleteCoeLab(String id) {

        CoeLab coeLab = findCoeLabById(id);

        // Check whether any project is using this CoE Lab
        if (projectRepository.existsByCoeLabId(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete CoE Lab because it is being used by a project"
            );
        }

        coeLabRepository.delete(coeLab);
    }

    // Get Head User if provided
    private AppUser getHeadUser(String headUserId) {

        if (headUserId == null || headUserId.isBlank()) {
            return null;
        }

        return appUserRepository.findById(headUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Head user not found"
                ));
    }

    // Convert Entity to Response DTO
    private CoeLabResponse convertToResponse(CoeLab coeLab) {

        return new CoeLabResponse(
                coeLab.getId(),
                coeLab.getCode(),
                coeLab.getName(),
                coeLab.getUniversity(),
                coeLab.getLocation().getId(),
                coeLab.getHeadUser() != null
                        ? coeLab.getHeadUser().getId()
                        : null,
                coeLab.getCreatedAt(),
                coeLab.getUpdatedAt()
        );
    }
}
