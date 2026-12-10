package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.request.UserSkillRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.dto.response.UserSkillResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.entity.Skill;
import com.bridgelabz.labone.entity.UserSkill;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.*;
import com.bridgelabz.labone.service.AppUserService;
import com.bridgelabz.labone.service.DesignationService;
<<<<<<< Updated upstream
import com.bridgelabz.labone.service.ScopeService;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
=======
>>>>>>> Stashed changes
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.core.PropertyPath;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AppUserServiceImpl implements AppUserService {

    private static final Logger log = LoggerFactory.getLogger(AppUserServiceImpl.class);
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String GENERIC_ACCESS_DENIED = "You don't have access to LabOne";
    private static final String PERMISSION_MANAGE_PEOPLE = "MANAGE_PEOPLE";
    private static final String SCOPE_BELOW_CTO = "BELOW_CTO";

    private final AppUserRepository appUserRepository;
    private final DesignationRepository designationRepository;
    private final SkillRepository skillRepository;
    private final UserSkillRepository userSkillRepository;
    private final CoeLabRepository coeLabRepository;
    private final DesignationService designationService;
    private final Clock clock;
    private final ScopeService scopeService;

    @Autowired
    public AppUserServiceImpl(AppUserRepository appUserRepository,
                              DesignationRepository designationRepository,
                              SkillRepository skillRepository,
                              UserSkillRepository userSkillRepository,
                              CoeLabRepository coeLabRepository,
                              DesignationService designationService,
                              Clock clock,
                              ScopeService scopeService) {
        this.appUserRepository = appUserRepository;
        this.designationRepository = designationRepository;
        this.skillRepository = skillRepository;
        this.userSkillRepository = userSkillRepository;
        this.coeLabRepository = coeLabRepository;
        this.designationService = designationService;
        this.clock = clock;
        this.scopeService = scopeService;
    }

    @Override
    @Transactional
    public AppUserResponse createAppUser(AppUserRequest request) {
        ScopeContext scope = scopeService.currentScope();
        requireManagePeoplePermission(scope);
        requireActOnRank(scope, request.getDesignationCode());
        if (!scope.orgWide()) {
            requireCoELabWriteAccess(scope, request.getCoeLabId());
            if (request.getManagerId() != null && !scopeService.canAccessUser(scope, request.getManagerId())) {
                throw new ResourceNotFoundException("Manager", request.getManagerId());
            }
        }

        if (appUserRepository.existsByEmail(normalizeEmail(request.getEmail()))) {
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
<<<<<<< Updated upstream
                                               String designationCode, String status, String skill,
                                               Pageable pageable) {
        ScopeContext scope = scopeService.currentScope();

=======
                                                String designationCode, String status, String skill,
                                                Pageable pageable) {
>>>>>>> Stashed changes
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

        boolean scoped = !scope.orgWide();
        Collection<String> visibleUserIds = scoped ? scope.visibleUserIds() : List.of("");
        if (scoped && visibleUserIds.isEmpty()) {
            return Page.empty(pageable);
        }

        Page<AppUser> page = (skillParam != null)
                ? appUserRepository.findWithFiltersAndSkill(qParam, locationParam, coeParam, desgParam, statusParam, skillParam, scoped, visibleUserIds, pageable)
                : appUserRepository.findWithFilters(qParam, locationParam, coeParam, desgParam, statusParam, scoped, visibleUserIds, pageable);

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
        ScopeContext scope = scopeService.currentScope();
        scopeService.assertCanAccessUser(scope, id);
        return convertToResponse(findOrThrow(id), null);
    }

    @Override
    @Transactional
    public AppUserResponse updateAppUser(String id, AppUserRequest request) {
        ScopeContext scope = scopeService.currentScope();
        scopeService.assertCanAccessUser(scope, id);
        requireManagePeoplePermission(scope);

        AppUser appUser = findOrThrow(id);
        requireActOnRank(scope, appUser.getDesignationCode());
        requireActOnRank(scope, request.getDesignationCode());
        if (!scope.orgWide()) {
            requireCoELabWriteAccess(scope, appUser.getCoeLabId());
            requireCoELabWriteAccess(scope, request.getCoeLabId());
            if (request.getManagerId() != null && !scopeService.canAccessUser(scope, request.getManagerId())) {
                throw new ResourceNotFoundException("Manager", request.getManagerId());
            }
        }
        String normalizedEmail = normalizeEmail(request.getEmail());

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
                if (!STATUS_ACTIVE.equals(report.getStatus())) continue;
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
        ScopeContext scope = scopeService.currentScope();
        scopeService.assertCanAccessUser(scope, id);
        requireManagePeoplePermission(scope);

        AppUser appUser = findOrThrow(id);
        if (!scope.orgWide()) {
            requireCoELabWriteAccess(scope, appUser.getCoeLabId());
        }
        requireActOnRank(scope, appUser.getDesignationCode());

        if ("INACTIVE".equals(status) && appUserRepository.existsByManagerIdAndStatus(id, STATUS_ACTIVE)) {
            throw new ConflictException("Cannot deactivate: user has active direct reports");
        }

        appUser.setStatus(status);
        return convertToResponse(appUserRepository.save(appUser), null);
    }

    @Override
    @Transactional
    public AppUserResponse updateSkills(String id, List<UserSkillRequest> skills) {
        ScopeContext scope = scopeService.currentScope();
        if (!scope.userId().equals(id)) {
            scopeService.assertCanAccessUser(scope, id);
            requireManagePeoplePermission(scope);
        }
        AppUser appUser = findOrThrow(id);
        if (!scope.userId().equals(id)) {
            if (!scope.orgWide()) {
                requireCoELabWriteAccess(scope, appUser.getCoeLabId());
            }
            requireActOnRank(scope, appUser.getDesignationCode());
        }

        // Fix #1: reject duplicate skill names in one request
        Set<String> seen = new HashSet<>();
        for (UserSkillRequest req : skills) {
            if (!seen.add(req.getSkillName().toLowerCase(Locale.ROOT))) {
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
        ScopeContext scope = scopeService.currentScope();
        scopeService.assertCanAccessUser(scope, id);
        requireManagePeoplePermission(scope);

        AppUser appUser = findOrThrow(id);
        if (!scope.orgWide()) {
            requireCoELabWriteAccess(scope, appUser.getCoeLabId());
        }
        requireActOnRank(scope, appUser.getDesignationCode());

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

    @Override
    @Transactional
    public MeResponse authenticateGoogleUser(String email, String googleSubject) {
        if (email == null || email.isBlank() || googleSubject == null || googleSubject.isBlank()) {
            log.warn("Google sign-in rejected: missing email or subject claim");
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }

        String normalizedEmail = normalizeEmail(email);
        AppUser user = appUserRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> {
                    log.warn("Google sign-in rejected: unprovisioned account email={}", normalizedEmail);
                    return new BadCredentialsException(GENERIC_ACCESS_DENIED);
                });

        if (!STATUS_ACTIVE.equalsIgnoreCase(user.getStatus())) {
            log.warn("Google sign-in rejected: inactive user id={}", user.getId());
            throw new DisabledException(GENERIC_ACCESS_DENIED);
        }

        // Prevent another Google identity from claiming an already-bound provisioned user.
        if (user.getGoogleSubject() != null && !user.getGoogleSubject().equals(googleSubject)) {
            log.warn("Google sign-in rejected: subject mismatch for user id={}", user.getId());
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }

        Instant now = Instant.now(clock);
        if (user.getGoogleSubject() == null) {
            // TODO(BLO-20): emit an audit_log entry when google_subject is first bound (NFR-06).
            int updated = appUserRepository.bindGoogleSubjectIfNull(
                    user.getId(),
                    googleSubject,
                    now
            );

            if (updated == 1) {
                user.setGoogleSubject(googleSubject);
                user.setLastLoginAt(now);
                return toMeResponse(user);
            }

            AppUser refreshed = appUserRepository.findById(user.getId())
                    .orElseThrow(() -> new BadCredentialsException(GENERIC_ACCESS_DENIED));

            if (!googleSubject.equals(refreshed.getGoogleSubject())) {
                log.warn("Google sign-in rejected: subject mismatch for user id={}", user.getId());
                throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
            }

            refreshed.setLastLoginAt(now);
            return toMeResponse(appUserRepository.save(refreshed));
        }

        user.setLastLoginAt(now);
        return toMeResponse(appUserRepository.save(user));
    }

    @Override
    @Transactional(readOnly = true)
    public MeResponse getActiveUserProfile(String id) {
        AppUser user = appUserRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Session rejected: missing user id={}", id);
                    return new BadCredentialsException(GENERIC_ACCESS_DENIED);
                });
        if (!STATUS_ACTIVE.equalsIgnoreCase(user.getStatus())) {
            log.warn("Session rejected: deactivated user id={}", id);
            throw new DisabledException(GENERIC_ACCESS_DENIED);
        }
        return toMeResponse(user);
    }

    private MeResponse toMeResponse(AppUser user) {
        DesignationResponse designation;
        try {
            designation = designationService.getDesignationByCode(user.getDesignationCode());
        } catch (RuntimeException ex) {
            log.error("Auth rejected: designation lookup failed for user id={} designationCode={}",
                    user.getId(), user.getDesignationCode(), ex);
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }
        MeResponse.ScopeSummary scope = resolveScope(designation, user.getLocationId(), user.getCoeLabId());
        return new MeResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                new MeResponse.DesignationSummary(
                        designation.getCode(),
                        designation.getName(),
                        designation.getRank(),
                        Boolean.TRUE.equals(designation.getLogsTime())
                ),
                scope,
                designation.getHomeView()
        );
    }

    private void requireManagePeoplePermission(ScopeContext scope) {
        if (!scopeService.hasPermission(scope, PERMISSION_MANAGE_PEOPLE)) {
            throw new AccessDeniedException("Missing permission: " + PERMISSION_MANAGE_PEOPLE);
        }
    }

    private void requireCoELabWriteAccess(ScopeContext scope, String coeLabId) {
        if (scope.orgWide() || SCOPE_BELOW_CTO.equals(scope.scopeLevel())) {
            return;
        }
        if (scope.coeLabId() == null || !scope.coeLabId().equals(coeLabId)) {
            throw new AccessDeniedException("Cannot manage users outside your CoE lab");
        }
    }

    private void requireActOnRank(ScopeContext scope, String designationCode) {
        if (!scopeService.canActOnRank(scope, designationCode)) {
            throw new BusinessRuleException("Cannot act on a user with equal or higher rank");
        }
    }

    private static MeResponse.ScopeSummary resolveScope(DesignationResponse designation, String locationId, String coeLabId) {
        String scopeLevel = designation.getScopeLevel();
        if (scopeLevel != null && !scopeLevel.isBlank()) {
            return new MeResponse.ScopeSummary(scopeLevel, describeScopeLevel(scopeLevel), locationId, coeLabId);
        }
        return resolveScope(designation.getCode(), locationId, coeLabId);
    }

    private static String describeScopeLevel(String scopeLevel) {
        return switch (scopeLevel.toUpperCase(Locale.ROOT)) {
            case "ORG" -> "Whole org, all locations; system admin";
            case "ORG_BY_LOCATION" -> "Whole org, by location";
            case "BELOW_CTO" -> "Everyone ranked below CTO";
            case "COE_LAB_AND_REPORTING_LINE" -> "Their CoE lab + their reporting line";
            case "REPORTING_LINE" -> "Their reporting line";
            case "TEAM_AND_LED_PROJECTS" -> "Their team + members of projects they lead";
            default -> "Their own work";
        };
    }

    // Matches requirements §2 role scope definitions; query enforcement lives in ScopeService (BLO-10).
    private static MeResponse.ScopeSummary resolveScope(String designationCode, String locationId, String coeLabId) {
        if (designationCode == null) {
            return new MeResponse.ScopeSummary("OWN", "Their own work", locationId, coeLabId);
        }
        return switch (designationCode.toUpperCase(Locale.ROOT)) {
            case "CEO" -> new MeResponse.ScopeSummary(
                    "ORG", "Whole org, all locations; system admin", locationId, coeLabId);
            case "COO" -> new MeResponse.ScopeSummary(
                    "ORG_BY_LOCATION", "Whole org, by location", locationId, coeLabId);
            case "CTO" -> new MeResponse.ScopeSummary(
                    "BELOW_CTO", "Everyone ranked below CTO", locationId, coeLabId);
            case "COE_HEAD", "ASST_PRACTICE_HEAD" -> new MeResponse.ScopeSummary(
                    "COE_LAB_AND_REPORTING_LINE", "Their CoE lab + their reporting line", locationId, coeLabId);
            case "ENG_LEAD" -> new MeResponse.ScopeSummary(
                    "REPORTING_LINE", "Their reporting line", locationId, coeLabId);
            case "MODULE_LEAD" -> new MeResponse.ScopeSummary(
                    "TEAM_AND_LED_PROJECTS", "Their team + members of projects they lead", locationId, coeLabId);
            default -> new MeResponse.ScopeSummary(
                    "OWN", "Their own work", locationId, coeLabId);
        };
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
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
        appUser.setEmail(normalizeEmail(request.getEmail()));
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

        if (!STATUS_ACTIVE.equals(manager.getStatus())) {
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
