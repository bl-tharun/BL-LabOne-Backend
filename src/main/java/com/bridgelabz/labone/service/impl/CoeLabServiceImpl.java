package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.response.CoeLabResponse;
import com.bridgelabz.labone.entity.CoeLab;
import com.bridgelabz.labone.entity.Location;
import com.bridgelabz.labone.entity.AppUser;

import com.bridgelabz.labone.repository.CoeLabRepository;
import com.bridgelabz.labone.repository.LocationRepository;
import com.bridgelabz.labone.repository.AppUserRepository;

import com.bridgelabz.labone.service.AuditService;
import com.bridgelabz.labone.service.CoeLabService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.UUID;

@Service
@Transactional
public class CoeLabServiceImpl implements CoeLabService {

    private final CoeLabRepository coeLabRepository;
    private final LocationRepository locationRepository;
    private final AppUserRepository appUserRepository;
    private final AuditService auditService;

    public CoeLabServiceImpl(
            CoeLabRepository coeLabRepository,
            LocationRepository locationRepository,
            AppUserRepository appUserRepository,
            AuditService auditService) {

        this.coeLabRepository = coeLabRepository;
        this.locationRepository = locationRepository;
        this.appUserRepository = appUserRepository;
        this.auditService = auditService;
    }

    @Override
    public CoeLabResponse createCoeLab(CoeLabRequest request) {

        if (coeLabRepository.existsByCode(request.getCode())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "CoeLab code already exists");
        }

        if (coeLabRepository.existsByName(request.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "CoeLab name already exists");
        }

        Location location = locationRepository.findById(
                        request.getLocationId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Location not found"));

        AppUser headUser = null;

        if (request.getHeadUserId() != null
                && !request.getHeadUserId().isBlank()) {

            headUser = appUserRepository.findById(
                            request.getHeadUserId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Head user not found"));
        }

        CoeLab coeLab = new CoeLab();

        coeLab.setId(UUID.randomUUID().toString());
        coeLab.setCode(request.getCode());
        coeLab.setName(request.getName());
        coeLab.setUniversity(request.getUniversity());
        coeLab.setLocation(location);
        coeLab.setHeadUser(headUser);

        CoeLabResponse response = convertToResponse(coeLabRepository.save(coeLab));
        auditService.log("CREATE", "coe_lab", response.getId(), null,
                "CoeLab created: " + response.getCode(), null, response);
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public CoeLabResponse getCoeLabById(String id) {

        CoeLab coeLab = coeLabRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "CoeLab not found"));

        return convertToResponse(coeLab);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CoeLabResponse> getAllCoeLabs(String q, Pageable pageable) {

        Page<CoeLab> page = (q == null || q.isBlank())
                ? coeLabRepository.findAll(pageable)
                : coeLabRepository.findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase(q.strip(), q.strip(), pageable);

        return page.map(this::convertToResponse);
    }

    @Override
    public CoeLabResponse updateCoeLab(String id, CoeLabRequest request) {

        CoeLab coeLab = coeLabRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "CoeLab not found"));

        if (!coeLab.getCode().equals(request.getCode())
                && coeLabRepository.existsByCode(request.getCode())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "CoeLab code already exists");
        }

        if (!coeLab.getName().equals(request.getName())
                && coeLabRepository.existsByName(request.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "CoeLab name already exists");
        }

        Location location = locationRepository.findById(
                        request.getLocationId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Location not found"));

        AppUser headUser = null;

        if (request.getHeadUserId() != null
                && !request.getHeadUserId().isBlank()) {

            headUser = appUserRepository.findById(
                            request.getHeadUserId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Head user not found"));
        }

        CoeLabResponse before = convertToResponse(coeLab);

        coeLab.setCode(request.getCode());
        coeLab.setName(request.getName());
        coeLab.setUniversity(request.getUniversity());
        coeLab.setLocation(location);
        coeLab.setHeadUser(headUser);

        CoeLabResponse after = convertToResponse(coeLabRepository.save(coeLab));
        auditService.log("UPDATE", "coe_lab", id, null,
                "CoeLab updated: " + after.getCode(), before, after);
        return after;
    }

    @Override
    public void deleteCoeLab(String id) {

        CoeLab coeLab = coeLabRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "CoeLab not found"));

        CoeLabResponse before = convertToResponse(coeLab);
        coeLabRepository.delete(coeLab);
        auditService.log("DELETE", "coe_lab", id, null,
                "CoeLab deleted: " + coeLab.getCode(), before, null);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isHeadOfAnyLab(String userId) {
        return coeLabRepository.existsByHeadUserId(userId);
    }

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
