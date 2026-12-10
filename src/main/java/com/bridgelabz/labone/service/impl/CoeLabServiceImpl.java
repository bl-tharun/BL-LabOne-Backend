package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.response.CoeLabResponse;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.CoeLab;
import com.bridgelabz.labone.entity.Location;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.CoeLabRepository;
import com.bridgelabz.labone.repository.LocationRepository;
import com.bridgelabz.labone.constant.AuditConstants;
import com.bridgelabz.labone.service.AuditService;
import com.bridgelabz.labone.service.CoeLabService;
import com.bridgelabz.labone.service.ScopeService;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CoeLabServiceImpl implements CoeLabService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String PERMISSION_MANAGE_COE_LABS = "MANAGE_COE_LABS";

    private final CoeLabRepository coeLabRepository;
    private final LocationRepository locationRepository;
    private final AppUserRepository appUserRepository;
    private final ScopeService scopeService;
    private final AuditService auditService;

    public CoeLabServiceImpl(
            CoeLabRepository coeLabRepository,
            LocationRepository locationRepository,
            AppUserRepository appUserRepository,
            ScopeService scopeService,
            AuditService auditService) {
        this.coeLabRepository = coeLabRepository;
        this.locationRepository = locationRepository;
        this.appUserRepository = appUserRepository;
        this.scopeService = scopeService;
        this.auditService = auditService;
    }

    @Override
    public CoeLabResponse createCoeLab(CoeLabRequest request) {
        String code = request.getCode().strip().toUpperCase(Locale.ROOT);
        String name = request.getName().strip();
        String university = request.getUniversity().strip();
        String locationId = request.getLocationId().strip();
        String headUserId = normalizeOptional(request.getHeadUserId());

        if (coeLabRepository.existsByCode(code)) {
            throw new ConflictException("CoeLab code already exists");
        }

        if (coeLabRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("CoeLab name already exists");
        }

        Location location = locationRepository.findById(locationId)
                .orElseThrow(() -> new ResourceNotFoundException("Location", locationId));

        AppUser headUser = resolveHeadUser(headUserId, null);

        CoeLab coeLab = new CoeLab();
        coeLab.setId(UUID.randomUUID().toString());
        coeLab.setCode(code);
        coeLab.setName(name);
        coeLab.setUniversity(university);
        coeLab.setLocation(location);
        coeLab.setHeadUser(headUser);

        CoeLabResponse response = convertToResponse(coeLabRepository.save(coeLab));
        auditService.log(AuditConstants.CREATE, AuditConstants.ENTITY_COE_LAB, response.getId(), null,
                "CoeLab created: " + response.getCode(), null, response);
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public CoeLabResponse getCoeLabById(String id) {
        CoeLab coeLab = coeLabRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("CoeLab", id));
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
                .orElseThrow(() -> new ResourceNotFoundException("CoeLab", id));

        String code = request.getCode().strip().toUpperCase(Locale.ROOT);
        String name = request.getName().strip();
        String university = request.getUniversity().strip();
        String locationId = request.getLocationId().strip();
        String headUserId = normalizeOptional(request.getHeadUserId());

        if (coeLabRepository.existsByCodeAndIdNot(code, id)) {
            throw new ConflictException("CoeLab code already exists");
        }

        if (coeLabRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("CoeLab name already exists");
        }

        Location location = locationRepository.findById(locationId)
                .orElseThrow(() -> new ResourceNotFoundException("Location", locationId));

        // Re-check the head only when it changes, so a lab whose head was later deactivated can still be edited.
        String currentHeadId = coeLab.getHeadUser() != null ? coeLab.getHeadUser().getId() : null;
        AppUser headUser = Objects.equals(headUserId, currentHeadId)
                ? coeLab.getHeadUser()
                : resolveHeadUser(headUserId, id);

        CoeLabResponse before = convertToResponse(coeLab);

        coeLab.setCode(code);
        coeLab.setName(name);
        coeLab.setUniversity(university);
        coeLab.setLocation(location);
        coeLab.setHeadUser(headUser);

        CoeLabResponse after = convertToResponse(coeLabRepository.save(coeLab));
        auditService.log(AuditConstants.UPDATE, AuditConstants.ENTITY_COE_LAB, id, null,
                "CoeLab updated: " + after.getCode(), before, after);
        return after;
    }

    @Override
    public void deleteCoeLab(String id) {
        ScopeContext scope = scopeService.currentScope();
        if (!scopeService.hasPermission(scope, PERMISSION_MANAGE_COE_LABS)) {
            throw new AccessDeniedException("Missing permission: " + PERMISSION_MANAGE_COE_LABS);
        }

        CoeLab coeLab = coeLabRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("CoeLab", id));

        if (coeLabRepository.countProjectsByCoeLabId(id) > 0) {
            throw new ConflictException("Cannot delete CoE lab: it is in use by projects");
        }

        if (appUserRepository.existsByCoeLabId(id)) {
            throw new ConflictException("Cannot delete CoE lab: it is in use by users");
        }

        CoeLabResponse before = convertToResponse(coeLab);
        coeLabRepository.delete(coeLab);
        auditService.log(AuditConstants.DELETE, AuditConstants.ENTITY_COE_LAB, id, null,
                "CoeLab deleted: " + coeLab.getCode(), before, null);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isHeadOfAnyLab(String userId) {
        return coeLabRepository.existsByHeadUserId(userId);
    }

    private AppUser resolveHeadUser(String headUserId, String labId) {
        if (headUserId == null) {
            return null;
        }
        AppUser headUser = appUserRepository.findById(headUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", headUserId));
        if (!STATUS_ACTIVE.equalsIgnoreCase(headUser.getStatus())) {
            throw new BusinessRuleException("Head user must be ACTIVE");
        }
        if (!AppConstants.ROLE_COE_HEAD.equalsIgnoreCase(headUser.getDesignationCode())) {
            throw new BusinessRuleException("Head user must have the COE_HEAD designation");
        }
        boolean alreadyHeadsAnotherLab = (labId == null)
                ? coeLabRepository.existsByHeadUserId(headUserId)
                : coeLabRepository.existsByHeadUserIdAndIdNot(headUserId, labId);
        if (alreadyHeadsAnotherLab) {
            throw new BusinessRuleException("User already heads another CoE lab");
        }
        return headUser;
    }

    private static String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }

    private CoeLabResponse convertToResponse(CoeLab coeLab) {
        return new CoeLabResponse(
                coeLab.getId(),
                coeLab.getCode(),
                coeLab.getName(),
                coeLab.getUniversity(),
                coeLab.getLocation().getId(),
                coeLab.getHeadUser() != null ? coeLab.getHeadUser().getId() : null,
                coeLab.getCreatedAt(),
                coeLab.getUpdatedAt()
        );
    }
}
