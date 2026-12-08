
package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.request.UserSkillRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.UserSkillResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.entity.Skill;
import com.bridgelabz.labone.entity.UserSkill;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.CoeLabRepository;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.repository.SkillRepository;
import com.bridgelabz.labone.repository.UserSkillRepository;
import com.bridgelabz.labone.service.AppUserService;

import org.springframework.data.domain.Page;
import org.springframework.data.core.PropertyPath;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AppUserServiceImpl implements AppUserService {

    private final AppUserRepository appUserRepository;
    private final DesignationRepository designationRepository;
    private final SkillRepository skillRepository;
    private final UserSkillRepository userSkillRepository;
    private final CoeLabRepository coeLabRepository;

    public AppUserServiceImpl(AppUserRepository appUserRepository,
                              DesignationRepository designationRepository,
                              SkillRepository skillRepository,
                              UserSkillRepository userSkillRepository,
                              CoeLabRepository coeLabRepository) {
        this.appUserRepository = appUserRepository;
        this.designationRepository = designationRepository;
        this.skillRepository = skillRepository;
        this.userSkillRepository = userSkillRepository;
        this.coeLabRepository = coeLabRepository;
    }

    @Override
    @Transactional
    public AppUserResponse createAppUser(AppUserRequest request) {
        if (appUserRepository.existsByEmail(request.getEmail().toLowerCase().strip())) {
            throw new ConflictException("Email already exists");
        }

        AppUser appUser = new AppUser();
        mapRequestToEntity(request, appUser);

        if (request.getManagerId() != null) {
            validateManager(request.getManagerId(), appUser.getDesignationCode(), null);
        }

        return convertToResponse(appUserRepository.save(appUser), null);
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

        // Fix #3: load skills for the whole page in one query instead of per-user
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
        return convertToResponse(findOrThrow(id), null);
    }

    @Override
    @Transactional
    public AppUserResponse updateAppUser(String id, AppUserRequest request) {
        AppUser appUser = findOrThrow(id);
        String normalizedEmail = request.getEmail().toLowerCase().strip();

        if (appUserRepository.existsByEmailAndIdNot(normalizedEmail, id)) {
            throw new ConflictException("Email already exists");
        }

        String oldDesignationCode = appUser.getDesignationCode();
        mapRequestToEntity(request, appUser);

        if (request.getManagerId() != null) {
            validateManager(request.getManagerId(), appUser.getDesignationCode(), id);
        }

        // Fix #4: if designation changed, ensure all direct reports still rank below new designation
        if (!appUser.getDesignationCode().equals(oldDesignationCode)) {
            Designation newDesig = designationRepository.findById(appUser.getDesignationCode())
                    .orElseThrow(() -> new BusinessRuleException("Designation not found: " + appUser.getDesignationCode()));
            List<AppUser> directReports = appUserRepository.findByManagerId(id);
            for (AppUser report : directReports) {
                if (!"ACTIVE".equals(report.getStatus())) continue;
                Designation reportDesig = designationRepository.findById(report.getDesignationCode()).orElse(null);
                if (reportDesig != null && newDesig.getRank() <= reportDesig.getRank()) {
                    throw new BusinessRuleException(
                            "Cannot change designation: direct report " + report.getFullName()
                            + " (" + report.getDesignationCode() + ") would rank at or above the new designation");
                }
            }
        }

        return convertToResponse(appUserRepository.save(appUser), null);
    }

    @Override
    @Transactional
    public AppUserResponse updateStatus(String id, String status) {
        AppUser appUser = findOrThrow(id);

        if ("INACTIVE".equals(status) && appUserRepository.existsByManagerIdAndStatus(id, "ACTIVE")) {
            throw new ConflictException("Cannot deactivate: user has active direct reports");
        }

        appUser.setStatus(status);
        return convertToResponse(appUserRepository.save(appUser), null);
    }

    @Override
    @Transactional
    public AppUserResponse updateSkills(String id, List<UserSkillRequest> skills) {
        AppUser appUser = findOrThrow(id);

        // Fix #1: reject duplicate skill names in one request
        Set<String> seen = new HashSet<>();
        for (UserSkillRequest req : skills) {
            if (!seen.add(req.getSkillName().toLowerCase())) {
                throw new BusinessRuleException("Duplicate skill in request: " + req.getSkillName());
            }
        }

        // Fix #1: update existing rows in place, only delete skills removed from the list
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

        return convertToResponse(appUser, null);
    }

    @Override
    @Transactional
    public void deleteAppUser(String id) {
        AppUser appUser = findOrThrow(id);

        if (!appUserRepository.findByManagerId(id).isEmpty()) {
            throw new ConflictException("Cannot delete: user has direct reports");
        }

        // Fix #8: check FK references before delete
        if (coeLabRepository.existsByHeadUserId(id)) {
            throw new ConflictException("Cannot delete: user is set as a CoeLab head");
        }
        if (userSkillRepository.existsByVerifiedBy(id)) {
            throw new ConflictException("Cannot delete: user has verified skills for other users");
        }

        userSkillRepository.deleteByUserId(id);
        appUserRepository.delete(appUser);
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
        // Fix #9: lowercase and strip email before storing
        appUser.setEmail(request.getEmail().toLowerCase().strip());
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

        Designation userDesig = designationRepository.findById(userDesignationCode)
                .orElseThrow(() -> new BusinessRuleException("Designation not found: " + userDesignationCode));

        Designation managerDesig = designationRepository.findById(manager.getDesignationCode())
                .orElseThrow(() -> new BusinessRuleException("Manager designation not found"));

        if (managerDesig.getRank() <= userDesig.getRank()) {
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

    // Used by GET /{id} — loads skills fresh from DB
    private AppUserResponse convertToResponse(AppUser appUser, Object ignored) {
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
