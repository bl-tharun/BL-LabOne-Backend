
package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.response.CoeLabResponse;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.CoeLab;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.entity.Location;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.CoeLabRepository;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.repository.LocationRepository;
import com.bridgelabz.labone.service.CoeLabService;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CoeLabServiceImpl implements CoeLabService {

    private static final short DEFAULT_MIN_COELAB_ADMIN_RANK = 90;
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final CoeLabRepository coeLabRepository;
    private final LocationRepository locationRepository;
    private final AppUserRepository appUserRepository;
    private final DesignationRepository designationRepository;

    public CoeLabServiceImpl(
            CoeLabRepository coeLabRepository,
            LocationRepository locationRepository,
            AppUserRepository appUserRepository,
            DesignationRepository designationRepository) {
        this.coeLabRepository = coeLabRepository;
        this.locationRepository = locationRepository;
        this.appUserRepository = appUserRepository;
        this.designationRepository = designationRepository;
    }

    @Override
    public CoeLabResponse createCoeLab(CoeLabRequest request) {
        String code = request.getCode().strip();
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

        AppUser headUser = resolveHeadUser(headUserId);

        CoeLab coeLab = new CoeLab();
        coeLab.setId(UUID.randomUUID().toString());
        coeLab.setCode(code);
        coeLab.setName(name);
        coeLab.setUniversity(university);
        coeLab.setLocation(location);
        coeLab.setHeadUser(headUser);

        CoeLab savedCoeLab = coeLabRepository.save(coeLab);
        return convertToResponse(savedCoeLab);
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

        String code = request.getCode().strip();
        String name = request.getName().strip();
        String university = request.getUniversity().strip();
        String locationId = request.getLocationId().strip();
        String headUserId = normalizeOptional(request.getHeadUserId());

        if (coeLabRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw new ConflictException("CoeLab code already exists");
        }

        if (coeLabRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("CoeLab name already exists");
        }

        Location location = locationRepository.findById(locationId)
                .orElseThrow(() -> new ResourceNotFoundException("Location", locationId));

        AppUser headUser = resolveHeadUser(headUserId);

        coeLab.setCode(code);
        coeLab.setName(name);
        coeLab.setUniversity(university);
        coeLab.setLocation(location);
        coeLab.setHeadUser(headUser);

        CoeLab updatedCoeLab = coeLabRepository.save(coeLab);
        return convertToResponse(updatedCoeLab);
    }

    @Override
    public void deleteCoeLab(String id) {
        MeResponse caller = verifyDeleteAuthorizationAndRank();

        CoeLab coeLab = coeLabRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("CoeLab", id));

        verifyHierarchyAgainstHeadUser(caller, coeLab.getHeadUser());

        if (coeLabRepository.countProjectsByCoeLabId(id) > 0) {
            throw new ConflictException("Cannot delete CoE lab: it is in use by projects");
        }

        if (appUserRepository.existsByCoeLabId(id)) {
            throw new ConflictException("Cannot delete CoE lab: it is in use by users");
        }

        coeLabRepository.delete(coeLab);
    }

    private MeResponse verifyDeleteAuthorizationAndRank() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }

        if (auth.getPrincipal() instanceof MeResponse caller) {
            String roleCode = caller.designation() != null ? caller.designation().code() : null;
            if (!AppConstants.ROLE_CEO.equalsIgnoreCase(roleCode) && !AppConstants.ROLE_CTO.equalsIgnoreCase(roleCode)) {
                throw new AccessDeniedException("Only CEO or CTO can delete CoE labs");
            }
            short minRank = designationRepository.findById(AppConstants.ROLE_CTO)
                    .map(Designation::getRank)
                    .orElse(DEFAULT_MIN_COELAB_ADMIN_RANK);
            if (caller.designation().rank() < minRank) {
                throw new BusinessRuleException("Caller designation rank is insufficient to delete CoE labs");
            }
            return caller;
        }

        boolean permitted = auth.getAuthorities().stream()
                .anyMatch(a -> ("ROLE_" + AppConstants.ROLE_CEO).equals(a.getAuthority())
                        || ("ROLE_" + AppConstants.ROLE_CTO).equals(a.getAuthority()));
        if (!permitted) {
            throw new AccessDeniedException("Only CEO or CTO can delete CoE labs");
        }
        return null;
    }

    private void verifyHierarchyAgainstHeadUser(MeResponse caller, AppUser headUser) {
        if (caller == null || headUser == null || AppConstants.ROLE_CEO.equalsIgnoreCase(caller.designation().code())) {
            return;
        }
        Designation headDesig = designationRepository.findById(headUser.getDesignationCode()).orElse(null);
        if (headDesig != null && headDesig.getRank() != null
                && caller.designation().rank() <= headDesig.getRank()) {
            throw new BusinessRuleException(
                    "Caller designation rank must be higher than the CoE Lab head's rank");
        }
    }

    private AppUser resolveHeadUser(String headUserId) {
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
        boolean alreadyHeadsAnotherLab = (headUser.getCoeLabId() == null)
                ? coeLabRepository.existsByHeadUserId(headUserId)
                : coeLabRepository.existsByHeadUserIdAndIdNot(headUserId, headUser.getCoeLabId());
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
