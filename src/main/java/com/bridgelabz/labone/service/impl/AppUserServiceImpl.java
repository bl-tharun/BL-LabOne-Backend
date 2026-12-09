package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.request.UserSkillRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.dto.response.UserSkillResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.Skill;
import com.bridgelabz.labone.entity.UserSkill;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.SkillRepository;
import com.bridgelabz.labone.repository.UserSkillRepository;
import com.bridgelabz.labone.service.AppUserService;
import com.bridgelabz.labone.service.AuditService;
import com.bridgelabz.labone.service.CoeLabService;
import com.bridgelabz.labone.service.DesignationService;

import org.springframework.data.domain.Page;
import org.springframework.data.core.PropertyPath;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AppUserServiceImpl implements AppUserService {

    private final AppUserRepository appUserRepository;
    private final SkillRepository skillRepository;
    private final UserSkillRepository userSkillRepository;
    private final DesignationService designationService;
    private final CoeLabService coeLabService;
    private final AuditService auditService;

    public AppUserServiceImpl(AppUserRepository appUserRepository,
                              SkillRepository skillRepository,
                              UserSkillRepository userSkillRepository,
                              DesignationService designationService,
                              CoeLabService coeLabService,
                              AuditService auditService) {
        this.appUserRepository = appUserRepository;
        this.skillRepository = skillRepository;
        this.userSkillRepository = userSkillRepository;
        this.designationService = designationService;
        this.coeLabService = coeLabService;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public AppUserResponse createAppUser(AppUserRequest request) {
        if (appUserRepository.existsByEmail(request.getEmail().toLowerCase(Locale.ROOT).strip())) {
            throw new ConflictException("Email already exists");
        }

        AppUser appUser = new AppUser();
        mapRequestToEntity(request, appUser);

        if (request.getManagerId() != null) {
            validateManager(request.getManagerId(), appUser.getDesignationCode(), null);
        }

        AppUserResponse response = loadAndConvertToResponse(appUserRepository.save(appUser));
        auditService.log("CREATE", "app_user", response.getId(), response.getId(),
                "User created: " + response.getEmail(), null, response);
        return response;
    }

    @Override
    public Page<AppUserResponse> getAllAppUsers(String q, String locationId, String coeLabId,
                                               String designationCode, String status, String skill,
                                               Pageable pageable) {
        // The list uses @Query methods, where an unknown sort field surfaces from Hibernate as a 500.
        // Resolving it here throws PropertyReferenceException, which the handler turns into 400.
        // The resolved name is passed on because "Email" resolves here but Hibernate only knows "email".
        Sort sort = Sort.by(pageable.getSort().stream()
                .map(order -> order.withProperty(PropertyPath.from(order.getProperty(), AppUser.class).toDotPath()))
                .toList());
        pageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);

        String qParam = (q == null || q.isBlank()) ? null : q.strip();
        String locationParam = (locationId == null || locationId.isBlank()) ? null : locationId;
        String coeParam = (coeLabId == null || coeLabId.isBlank()) ? null : coeLabId;
        String desgParam = (designationCode == null || designationCode.isBlank()) ? null : designationCode;
        String statusParam = (status == null || status.isBlank()) ? null : status;
        String skillParam = (skill == null || skill.isBlank()) ? null : skill;

        Page<AppUser> page = (skillParam != null)
                ? appUserRepository.findWithFiltersAndSkill(qParam, locationParam, coeParam, desgParam, statusParam, skillParam, pageable)
                : appUserRepository.findWithFilters(qParam, locationParam, coeParam, desgParam, statusParam, pageable);

        List<String> ids = page.getContent().stream().map(AppUser::getId).collect(Collectors.toList());
        Map<String, List<UserSkill>> skillsByUser = ids.isEmpty()
                ? Map.of()
                : userSkillRepository.findByUserIdIn(ids).stream().collect(Collectors.groupingBy(UserSkill::getUserId));

        List<Short> skillIds = skillsByUser.values().stream()
                .flatMap(List::stream).map(UserSkill::getSkillId).distinct().collect(Collectors.toList());
        Map<Short, Skill> skillMap = skillIds.isEmpty()
                ? Map.of()
                : skillRepository.findAllById(skillIds).stream().collect(Collectors.toMap(Skill::getId, s -> s));

        return page.map(u -> convertToResponse(u, skillsByUser.getOrDefault(u.getId(), List.of()), skillMap));
    }

    @Override
    public AppUserResponse getAppUserById(String id) {
        return loadAndConvertToResponse(findOrThrow(id));
    }

    @Override
    @Transactional
    public AppUserResponse updateAppUser(String id, AppUserRequest request) {
        AppUser appUser = findOrThrow(id);
        String normalizedEmail = request.getEmail().toLowerCase(Locale.ROOT).strip();

        if (appUserRepository.existsByEmailAndIdNot(normalizedEmail, id)) {
            throw new ConflictException("Email already exists");
        }

        AppUserResponse before = loadAndConvertToResponse(appUser);
        String oldDesignationCode = appUser.getDesignationCode();
        mapRequestToEntity(request, appUser);

        if (request.getManagerId() != null) {
            validateManager(request.getManagerId(), appUser.getDesignationCode(), id);
        }

        if (!appUser.getDesignationCode().equals(oldDesignationCode)) {
            checkDemotionGuard(id, appUser.getDesignationCode());
        }

        AppUserResponse after = loadAndConvertToResponse(appUserRepository.save(appUser));
        auditService.log("UPDATE", "app_user", id, id,
                "User updated: " + after.getEmail(), before, after);
        return after;
    }

    @Override
    @Transactional
    public AppUserResponse updateStatus(String id, String status) {
        AppUser appUser = findOrThrow(id);

        if ("INACTIVE".equals(status) && appUserRepository.existsByManagerIdAndStatus(id, "ACTIVE")) {
            throw new ConflictException("Cannot deactivate: user has active direct reports");
        }

        String oldStatus = appUser.getStatus();
        appUser.setStatus(status);
        AppUserResponse after = loadAndConvertToResponse(appUserRepository.save(appUser));
        auditService.log("UPDATE_STATUS", "app_user", id, id,
                "Status changed from " + oldStatus + " to " + status, null, after);
        return after;
    }

    @Override
    @Transactional
    public AppUserResponse updateSkills(String id, List<UserSkillRequest> skills) {
        AppUser appUser = findOrThrow(id);

        Set<String> seen = new HashSet<>();
        for (UserSkillRequest req : skills) {
            if (!seen.add(req.getSkillName().toLowerCase(Locale.ROOT))) {
                throw new BusinessRuleException("Duplicate skill in request: " + req.getSkillName());
            }
        }

        Map<Short, UserSkill> existingMap = userSkillRepository.findByUserId(id)
                .stream().collect(Collectors.toMap(UserSkill::getSkillId, us -> us));

        Set<Short> requestedIds = new HashSet<>();
        List<UserSkill> toSave = new ArrayList<>();
        for (UserSkillRequest req : skills) {
            Skill skill = skillRepository.findByNameIgnoreCase(req.getSkillName())
                    .orElseGet(() -> createSkill(req.getSkillName()));
            requestedIds.add(skill.getId());
            UserSkill us = existingMap.getOrDefault(skill.getId(), new UserSkill(id, skill.getId(), req.getLevel()));
            us.setLevel(req.getLevel());
            toSave.add(us);
        }

        List<UserSkill> toDelete = existingMap.values().stream()
                .filter(us -> !requestedIds.contains(us.getSkillId()))
                .collect(Collectors.toList());
        if (!toDelete.isEmpty()) userSkillRepository.deleteAll(toDelete);
        userSkillRepository.saveAll(toSave);
        userSkillRepository.flush();

        AppUserResponse after = loadAndConvertToResponse(appUser);
        auditService.log("UPDATE_SKILLS", "app_user", id, id,
                "Skills updated for: " + appUser.getEmail(), null, after);
        return after;
    }

    @Override
    @Transactional
    public void deleteAppUser(String id) {
        AppUser appUser = findOrThrow(id);

        if (!appUserRepository.findByManagerId(id).isEmpty()) {
            throw new ConflictException("Cannot delete: user has direct reports");
        }

        if (coeLabService.isHeadOfAnyLab(id)) {
            throw new ConflictException("Cannot delete: user is set as a CoeLab head");
        }
        if (userSkillRepository.existsByVerifiedBy(id)) {
            throw new ConflictException("Cannot delete: user has verified skills for other users");
        }

        AppUserResponse before = loadAndConvertToResponse(appUser);
        userSkillRepository.deleteByUserId(id);
        appUserRepository.delete(appUser);
        auditService.log("DELETE", "app_user", id, id,
                "User deleted: " + appUser.getEmail(), before, null);
    }

    private void checkDemotionGuard(String userId, String newDesignationCode) {
        short newRank = designationService.getDesignationByCode(newDesignationCode).getRank();
        List<AppUser> directReports = appUserRepository.findByManagerId(userId);
        for (AppUser report : directReports) {
            if (!"ACTIVE".equals(report.getStatus())) continue;
            try {
                short reportRank = designationService.getDesignationByCode(report.getDesignationCode()).getRank();
                if (newRank <= reportRank) {
                    throw new BusinessRuleException(
                            "Cannot change designation: direct report " + report.getFullName()
                            + " (" + report.getDesignationCode() + ") would rank at or above the new designation");
                }
            } catch (ResponseStatusException ignored) {
                // report has an unknown designation code — cannot block demotion
            }
        }
    }

    private Skill createSkill(String name) {
        Skill skill = new Skill(name);
        skill.setId((short) skillRepository.nextId());
        skillRepository.insert(skill.getId(), name);
        return skill;
    }

    private AppUser findOrThrow(String id) {
        return appUserRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    private void mapRequestToEntity(AppUserRequest request, AppUser appUser) {
        appUser.setEmail(request.getEmail().toLowerCase(Locale.ROOT).strip());
        appUser.setFullName(request.getFullName());
        appUser.setDesignationCode(request.getDesignationCode());
        appUser.setLocationId(request.getLocationId());
        appUser.setCoeLabId(request.getCoeLabId());
        appUser.setBaseCode(request.getBaseCode());
        appUser.setManagerId(request.getManagerId());
        appUser.setQualification(request.getQualification());
        appUser.setBranch(request.getBranch());
        appUser.setTotalExpMonths(request.getTotalExpMonths());
        appUser.setBlExpMonths(request.getBlExpMonths());
        appUser.setJoinedOn(request.getJoinedOn());
        if (request.getCapacityHours() != null) {
            appUser.setCapacityHours(request.getCapacityHours());
        }
    }

    private void validateManager(String managerId, String userDesignationCode, String userId) {
        AppUser manager = appUserRepository.findById(managerId)
                .orElseThrow(() -> new ResourceNotFoundException("Manager", managerId));

        if (!"ACTIVE".equals(manager.getStatus())) {
            throw new BusinessRuleException("Manager must be ACTIVE");
        }

        short userRank = designationService.getDesignationByCode(userDesignationCode).getRank();
        short managerRank = designationService.getDesignationByCode(manager.getDesignationCode()).getRank();

        if (managerRank <= userRank) {
            throw new BusinessRuleException("Manager must have a higher rank than the user");
        }

        if (userId != null) {
            checkNoReportingLoop(userId, managerId);
        }
    }

    private void checkNoReportingLoop(String userId, String proposedManagerId) {
        Set<String> visited = new HashSet<>();
        String current = proposedManagerId;
        while (current != null) {
            if (current.equals(userId)) {
                throw new BusinessRuleException("Manager assignment would create a reporting loop");
            }
            if (!visited.add(current)) {
                break;
            }
            AppUser node = appUserRepository.findById(current).orElse(null);
            current = (node != null) ? node.getManagerId() : null;
        }
    }

    // Used by single-entity operations — loads skills fresh from DB
    private AppUserResponse loadAndConvertToResponse(AppUser appUser) {
        List<UserSkill> userSkills = userSkillRepository.findByUserId(appUser.getId());
        Map<Short, Skill> skillMap = userSkills.isEmpty() ? Map.of()
                : skillRepository.findAllById(userSkills.stream().map(UserSkill::getSkillId).collect(Collectors.toList()))
                        .stream().collect(Collectors.toMap(Skill::getId, s -> s));
        return convertToResponse(appUser, userSkills, skillMap);
    }

    // Used by list — receives pre-loaded skills to avoid N+1
    private AppUserResponse convertToResponse(AppUser appUser, List<UserSkill> userSkills, Map<Short, Skill> skillMap) {
        AppUserResponse response = new AppUserResponse();
        response.setId(appUser.getId());
        response.setEmail(appUser.getEmail());
        response.setFullName(appUser.getFullName());
        response.setDesignationCode(appUser.getDesignationCode());
        response.setLocationId(appUser.getLocationId());
        response.setCoeLabId(appUser.getCoeLabId());
        response.setBaseCode(appUser.getBaseCode());
        response.setManagerId(appUser.getManagerId());
        response.setQualification(appUser.getQualification());
        response.setBranch(appUser.getBranch());
        response.setTotalExpMonths(appUser.getTotalExpMonths());
        response.setBlExpMonths(appUser.getBlExpMonths());
        response.setJoinedOn(appUser.getJoinedOn());
        response.setCapacityHours(appUser.getCapacityHours());
        response.setStatus(appUser.getStatus());
        response.setCreatedAt(appUser.getCreatedAt());
        response.setUpdatedAt(appUser.getUpdatedAt());

        List<UserSkillResponse> skillResponses = new ArrayList<>();
        for (UserSkill us : userSkills) {
            Skill skill = skillMap.get(us.getSkillId());
            if (skill != null) {
                UserSkillResponse sr = new UserSkillResponse();
                sr.setSkillId(skill.getId());
                sr.setSkillName(skill.getName());
                sr.setLevel(us.getLevel());
                skillResponses.add(sr);
            }
        }
        response.setSkills(skillResponses);

        return response;
    }
}
