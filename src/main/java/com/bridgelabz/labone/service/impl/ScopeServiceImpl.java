package com.bridgelabz.labone.service.impl;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.service.ScopeService;

@Service
public class ScopeServiceImpl implements ScopeService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String GENERIC_ACCESS_DENIED = "You don't have access to LabOne";
    private static final String DESIGNATION_CEO = "CEO";
    private static final String REQUEST_SCOPE_CACHE_PREFIX = "labone.scopeContext.";

    private static final String SCOPE_ORG = "ORG";
    private static final String SCOPE_ORG_BY_LOCATION = "ORG_BY_LOCATION";
    private static final String SCOPE_BELOW_CTO = "BELOW_CTO";
    private static final String SCOPE_COE_LAB_AND_REPORTING_LINE = "COE_LAB_AND_REPORTING_LINE";
    private static final String SCOPE_REPORTING_LINE = "REPORTING_LINE";
    private static final String SCOPE_TEAM_AND_LED_PROJECTS = "TEAM_AND_LED_PROJECTS";
    private static final String SCOPE_OWN = "OWN";

    private final AppUserRepository appUserRepository;
    private final DesignationRepository designationRepository;
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    public ScopeServiceImpl(
            AppUserRepository appUserRepository,
            DesignationRepository designationRepository,
            ObjectProvider<JdbcTemplate> jdbcTemplateProvider) {
        this(appUserRepository, designationRepository,
                jdbcTemplateProvider != null ? jdbcTemplateProvider.getIfAvailable() : null);
    }

    public ScopeServiceImpl(
            AppUserRepository appUserRepository,
            DesignationRepository designationRepository,
            JdbcTemplate jdbcTemplate) {
        this.appUserRepository = appUserRepository;
        this.designationRepository = designationRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    public ScopeServiceImpl(
            AppUserRepository appUserRepository,
            DesignationRepository designationRepository) {
        this(appUserRepository, designationRepository, (JdbcTemplate) null);
    }

    @Override
    @Transactional(readOnly = true)
    public ScopeContext currentScope() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof MeResponse me)) {
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }

        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        String cacheKey = REQUEST_SCOPE_CACHE_PREFIX + me.id();
        if (requestAttributes != null) {
            Object cached = requestAttributes.getAttribute(cacheKey, RequestAttributes.SCOPE_REQUEST);
            if (cached instanceof ScopeContext scopeContext) {
                return scopeContext;
            }
        }

        ScopeContext resolved = resolveForUser(me.id());
        if (requestAttributes != null) {
            requestAttributes.setAttribute(cacheKey, resolved, RequestAttributes.SCOPE_REQUEST);
        }
        return resolved;
    }

    @Override
    @Transactional(readOnly = true)
    public ScopeContext resolveForUser(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }

        AppUser caller = appUserRepository.findById(userId)
                .orElseThrow(() -> new BadCredentialsException(GENERIC_ACCESS_DENIED));

        if (!STATUS_ACTIVE.equalsIgnoreCase(caller.getStatus())) {
            throw new DisabledException(GENERIC_ACCESS_DENIED);
        }

        String designationCode = caller.getDesignationCode();
        if (designationCode == null || designationCode.isBlank()) {
            throw new BadCredentialsException(GENERIC_ACCESS_DENIED);
        }

        Designation designation = designationRepository.findById(designationCode)
                .orElseThrow(() -> new BadCredentialsException(GENERIC_ACCESS_DENIED));

        String scopeLevel = designation.getScopeLevel() != null ? designation.getScopeLevel() : SCOPE_OWN;
        short rank = designation.getRank() != null ? designation.getRank() : 0;
        Set<String> permissions = designation.getPermissions() != null
                ? Set.copyOf(designation.getPermissions())
                : Set.of();

        boolean orgWide = SCOPE_ORG.equals(scopeLevel);
        Set<String> visibleUserIds;
        Set<String> directReportIds = Set.of();
        Set<String> ledProjectIds = Set.of();

        if (orgWide) {
            visibleUserIds = Set.of();
        } else if (SCOPE_ORG_BY_LOCATION.equals(scopeLevel)) {
            visibleUserIds = findUsersInLocation(caller.getId(), caller.getLocationId());
        } else if (SCOPE_BELOW_CTO.equals(scopeLevel)) {
            Set<String> visible = new HashSet<>();
            visible.add(caller.getId());
            List<String> lowerRankIds = appUserRepository.findUserIdsByDesignationRankLessThan(rank);
            if (lowerRankIds != null) {
                visible.addAll(lowerRankIds);
            }
            visibleUserIds = Set.copyOf(visible);
        } else if (isReportingLineScope(scopeLevel)) {
            ReportingLine reportingLine = collectReportingLine(caller.getId());
            directReportIds = reportingLine.directReportIds();
            if (SCOPE_TEAM_AND_LED_PROJECTS.equals(scopeLevel)) {
                ledProjectIds = findLedProjectIds(caller.getId());
            }
            visibleUserIds = resolveVisibleUserIds(
                    scopeLevel,
                    caller.getId(),
                    caller.getCoeLabId(),
                    reportingLine.allReportIds());
        } else {
            visibleUserIds = Set.of(caller.getId());
        }

        return new ScopeContext(
                caller.getId(),
                designation.getCode(),
                rank,
                scopeLevel,
                permissions,
                caller.getLocationId(),
                caller.getCoeLabId(),
                orgWide,
                visibleUserIds,
                directReportIds,
                ledProjectIds
        );
    }

    @Override
    public boolean hasPermission(ScopeContext scope, String permission) {
        if (scope == null || permission == null || permission.isBlank()) {
            return false;
        }
        return scope.permissions().contains(permission);
    }

    @Override
    public boolean canActOnRank(ScopeContext scope, String targetDesignationCode) {
        if (scope == null || targetDesignationCode == null || targetDesignationCode.isBlank()) {
            return false;
        }
        if (DESIGNATION_CEO.equalsIgnoreCase(scope.designationCode())) {
            return true;
        }
        return designationRepository.findById(targetDesignationCode)
                .map(target -> {
                    short targetRank = target.getRank() != null ? target.getRank() : 0;
                    return targetRank < scope.rank();
                })
                .orElse(false);
    }

    @Override
    public boolean canAccessUser(ScopeContext scope, String targetUserId) {
        if (scope == null || targetUserId == null || targetUserId.isBlank()) {
            return false;
        }
        if (scope.orgWide()) {
            return true;
        }
        return scope.visibleUserIds().contains(targetUserId);
    }

    @Override
    public void assertCanAccessUser(ScopeContext scope, String targetUserId) {
        if (!canAccessUser(scope, targetUserId)) {
            throw new ResourceNotFoundException("User", targetUserId);
        }
    }

    @Override
    public void assertInScope(boolean allowed, String resourceName, String resourceId) {
        if (!allowed) {
            throw new ResourceNotFoundException(resourceName, resourceId);
        }
    }

    private Set<String> findUsersInLocation(String callerId, String locationId) {
        Set<String> visible = new HashSet<>();
        visible.add(callerId);

        if (locationId == null || locationId.isBlank()) {
            return Set.copyOf(visible);
        }

        List<String> locationUserIds = appUserRepository.findActiveUserIdsByLocationId(locationId);
        if (locationUserIds != null) {
            visible.addAll(locationUserIds);
        }
        return Set.copyOf(visible);
    }

    private boolean isReportingLineScope(String scopeLevel) {
        return SCOPE_COE_LAB_AND_REPORTING_LINE.equals(scopeLevel)
                || SCOPE_REPORTING_LINE.equals(scopeLevel)
                || SCOPE_TEAM_AND_LED_PROJECTS.equals(scopeLevel);
    }

    private Set<String> resolveVisibleUserIds(
            String scopeLevel,
            String callerId,
            String coeLabId,
            Set<String> reportingLineIds) {

        Set<String> visible = new HashSet<>();
        visible.add(callerId);

        switch (scopeLevel) {
            case SCOPE_COE_LAB_AND_REPORTING_LINE -> {
                visible.addAll(reportingLineIds);
                if (coeLabId != null && !coeLabId.isBlank()) {
                    visible.addAll(findUsersInCoeLab(coeLabId));
                }
            }
            case SCOPE_REPORTING_LINE ->
                visible.addAll(reportingLineIds);
            case SCOPE_TEAM_AND_LED_PROJECTS -> {
                visible.addAll(reportingLineIds);
                visible.addAll(findLedProjectMemberIds(callerId));
            }
            default -> {
                // OWN or unrecognized scope_level: caller only
            }
        }
        return Set.copyOf(visible);
    }

    private ReportingLine collectReportingLine(String callerId) {
        Map<String, List<String>> childrenByManager = new HashMap<>();
        List<Object[]> rows = appUserRepository.findAllIdAndManagerId();
        if (rows != null) {
            for (Object[] row : rows) {
                if (row == null || row.length < 2) {
                    continue;
                }
                String id = row[0] instanceof String s ? s : null;
                String managerId = row[1] instanceof String s ? s : null;
                if (id != null && managerId != null) {
                    childrenByManager.computeIfAbsent(managerId, k -> new ArrayList<>()).add(id);
                }
            }
        }

        Set<String> visited = new HashSet<>();
        Set<String> directReports = new HashSet<>();
        Set<String> allReports = new HashSet<>();
        Queue<String> queue = new ArrayDeque<>();

        visited.add(callerId);
        queue.add(callerId);

        while (!queue.isEmpty()) {
            String managerId = queue.poll();
            List<String> reports = childrenByManager.get(managerId);
            if (reports == null) {
                continue;
            }
            for (String reportId : reports) {
                if (visited.add(reportId)) {
                    allReports.add(reportId);
                    if (callerId.equals(managerId)) {
                        directReports.add(reportId);
                    }
                    queue.add(reportId);
                }
            }
        }

        return new ReportingLine(Set.copyOf(directReports), Set.copyOf(allReports));
    }

    private Set<String> findUsersInCoeLab(String coeLabId) {
        Page<AppUser> page = appUserRepository.findWithFilters(
                null, null, coeLabId, null, null, Pageable.unpaged());
        if (page == null) {
            return Set.of();
        }
        Set<String> userIds = new HashSet<>();
        for (AppUser user : page.getContent()) {
            if (user.getId() != null) {
                userIds.add(user.getId());
            }
        }
        return Set.copyOf(userIds);
    }

    private Set<String> findLedProjectIds(String callerId) {
        if (jdbcTemplate == null) {
            return Set.of();
        }
        List<String> ids = jdbcTemplate.queryForList(
                "SELECT id FROM project WHERE lead_id = ?", String.class, callerId);
        return ids != null ? Set.copyOf(ids) : Set.of();
    }

    private Set<String> findLedProjectMemberIds(String callerId) {
        if (jdbcTemplate == null) {
            return Set.of();
        }
        List<String> ids = jdbcTemplate.queryForList(
                "SELECT DISTINCT pm.user_id FROM project_member pm "
                + "JOIN project p ON p.id = pm.project_id "
                + "WHERE p.lead_id = ?",
                String.class, callerId);
        return ids != null ? Set.copyOf(ids) : Set.of();
    }

    private record ReportingLine(Set<String> directReportIds, Set<String> allReportIds) {

    }
}
