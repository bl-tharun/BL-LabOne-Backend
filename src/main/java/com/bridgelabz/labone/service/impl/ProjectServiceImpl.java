package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.constant.AuditConstants;
import com.bridgelabz.labone.dto.request.ProjectMemberRequest;
import com.bridgelabz.labone.dto.request.ProjectMemberUpdateRequest;
import com.bridgelabz.labone.dto.request.ProjectRequest;
import com.bridgelabz.labone.dto.request.ProjectUpdateRequest;
import com.bridgelabz.labone.dto.response.ProjectAccess;
import com.bridgelabz.labone.dto.response.ProjectDetailResponse;
import com.bridgelabz.labone.dto.response.ProjectMemberResponse;
import com.bridgelabz.labone.dto.response.ProjectResponse;
import com.bridgelabz.labone.dto.response.ProjectTeamMemberResponse;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.CoeLab;
import com.bridgelabz.labone.entity.Project;
import com.bridgelabz.labone.entity.ProjectMember;
import com.bridgelabz.labone.entity.ProjectMemberId;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.CoeLabRepository;
import com.bridgelabz.labone.repository.ProjectMemberRepository;
import com.bridgelabz.labone.repository.ProjectRepository;
import com.bridgelabz.labone.repository.ProjectStatsRepository;
import com.bridgelabz.labone.service.AuditService;
import com.bridgelabz.labone.service.ProjectService;
import com.bridgelabz.labone.service.ScopeService;
import org.springframework.data.core.PropertyPath;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class ProjectServiceImpl implements ProjectService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String PERMISSION_MANAGE_PROJECTS = "MANAGE_PROJECTS";

    private static final String LEAD_ROLE = "Project lead";
    // Same as the column default; given to a former lead.
    private static final String DEFAULT_ROLE = "Developer";
    private static final short DEFAULT_PLANNED_HOURS_WEEK = 8;
    // For someone who becomes a member by being assigned a task (TSK-05)
    private static final short ASSIGNEE_PLANNED_HOURS_WEEK = 4;

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectStatsRepository projectStatsRepository;
    private final AppUserRepository appUserRepository;
    private final CoeLabRepository coeLabRepository;
    private final ScopeService scopeService;
    private final AuditService auditService;
    private final Clock clock;

    public ProjectServiceImpl(
            ProjectRepository projectRepository,
            ProjectMemberRepository projectMemberRepository,
            ProjectStatsRepository projectStatsRepository,
            AppUserRepository appUserRepository,
            CoeLabRepository coeLabRepository,
            ScopeService scopeService,
            AuditService auditService,
            Clock clock) {
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.projectStatsRepository = projectStatsRepository;
        this.appUserRepository = appUserRepository;
        this.coeLabRepository = coeLabRepository;
        this.scopeService = scopeService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Override
    public ProjectResponse createProject(ProjectRequest request) {
        ScopeContext scope = scopeService.currentScope();
        String name = request.getName().strip();
        String coeLabId = normalizeOptional(request.getCoeLabId());
        String leadId = request.getLeadId().strip();

        requireManagePermission(scope);
        requireCoeLabAccess(scope, coeLabId);
        validateDates(request);
        validateCoeLabExists(coeLabId);
        validateStaff(scope, leadId, "Project lead");
        if (projectRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Project name already exists");
        }

        Project project = new Project();
        mapRequestToEntity(request, project, name, coeLabId, leadId);
        project.setCreatedBy(scope.userId());
        project = projectRepository.save(project);
        addLeadAsMember(project, request, scope);

        ProjectResponse response = convertToResponse(project);
        auditService.log(AuditConstants.CREATE, AuditConstants.ENTITY_PROJECT, project.getId(), null,
                "Project created: " + project.getName(), null, response);
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProjectResponse> getAllProjects(String q, String coeLabId, String status, Pageable pageable) {
        ScopeContext scope = scopeService.currentScope();
        boolean allProjects = scope.managesAllProjects();

        Page<Project> page = projectRepository.findWithFilters(
                normalizeOptional(q), normalizeOptional(coeLabId), normalizeOptional(status),
                allProjects, scope.wholeCoeLabId(), allProjects ? List.of("") : scope.visibleUserIds(),
                withValidatedSort(pageable));

        Map<String, ProjectResponse> responses = convertToResponses(page.getContent());
        return page.map(project -> responses.get(project.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectDetailResponse getProjectById(String id) {
        ScopeContext scope = scopeService.currentScope();
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project", id));
        requireVisible(scope, project);

        LocalDate today = LocalDate.now(clock.withZone(AppConstants.ZONE_IST));
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        Map<String, Integer> minutesByUser = projectStatsRepository.findLoggedMinutesByUser(
                id, weekStart, weekStart.plusDays(5)); // Monday to Saturday
        Map<String, Integer> openTasksByUser = projectStatsRepository.findOpenTaskCountsByUser(id);

        ProjectResponse p = convertToResponse(project);
        List<ProjectTeamMemberResponse> team = p.members().stream()
                .map(m -> new ProjectTeamMemberResponse(
                        m.userId(), m.fullName(), m.designationCode(), m.locationId(), m.role(),
                        m.plannedHoursWeek(), m.lead(), m.addedAt(),
                        minutesByUser.getOrDefault(m.userId(), 0) / 60.0,
                        openTasksByUser.getOrDefault(m.userId(), 0)))
                .toList();

        return new ProjectDetailResponse(
                p.id(), p.name(), p.type(), p.coeLabId(), p.coeLabName(), p.leadId(), p.leadName(), p.status(),
                p.startDate(), p.endDate(), p.description(), p.plannedHoursWeek(), p.createdBy(), p.createdAt(),
                p.updatedAt(), projectStatsRepository.findKpis(id, today), weekStart, team, p.version());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProjectAccess> findVisibleProject(String id) {
        ScopeContext scope = scopeService.currentScope();
        return projectRepository.findById(id)
                .filter(project -> isVisible(scope, project))
                .map(project -> new ProjectAccess(id, project.getName(),
                        scope.userId().equals(project.getLeadId())
                                || projectMemberRepository.existsById(new ProjectMemberId(id, scope.userId()))));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, String> getProjectNames(Collection<String> ids) {
        return projectRepository.findAllById(ids).stream().collect(Collectors.toMap(Project::getId, Project::getName));
    }

    @Override
    public ProjectResponse updateProject(String id, ProjectUpdateRequest request) {
        ScopeContext scope = scopeService.currentScope();
        Project project = findManageableOrThrow(scope, id);
        if (request.getVersion() != project.getVersion()) {
            throw new ConflictException("The project was changed by someone else; reload and try again");
        }
        String name = request.getName().strip();
        String coeLabId = normalizeOptional(request.getCoeLabId());
        String leadId = request.getLeadId().strip();
        String oldLeadId = project.getLeadId();
        boolean leadChanged = !leadId.equals(oldLeadId);

        validateDates(request);
        if (!Objects.equals(coeLabId, project.getCoeLabId())) {
            requireCoeLabAccess(scope, coeLabId);
            validateCoeLabExists(coeLabId);
        }
        // Re-check the lead only when it changes, so a project whose lead was later deactivated can still be edited.
        if (leadChanged) {
            validateStaff(scope, leadId, "Project lead");
        }
        // Without a CoE lab the lead decides who manages the project: callers can't edit it out of their own scope.
        requireManageable(scope, coeLabId, leadId);
        if (projectRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("Project name already exists");
        }

        ProjectResponse before = convertToResponse(project);
        mapRequestToEntity(request, project, name, coeLabId, leadId);
        // Flushed so the response already has the new updatedAt and version.
        project = projectRepository.saveAndFlush(project);
        if (leadChanged) {
            moveLeadRole(project, oldLeadId, request, scope);
        }

        ProjectResponse after = convertToResponse(project);
        auditService.log(AuditConstants.UPDATE, AuditConstants.ENTITY_PROJECT, id, null,
                "Project updated: " + after.name(), before, after);
        if (leadChanged) {
            auditRoleChange(before, after, oldLeadId);
            auditRoleChange(before, after, leadId);
        }
        return after;
    }

    @Override
    public void deleteProject(String id) {
        ScopeContext scope = scopeService.currentScope();
        Project project = findManageableOrThrow(scope, id);

        if (projectStatsRepository.hasTasks(id)) {
            throw new ConflictException("Cannot delete project: it has tasks; set its status to COMPLETED instead");
        }
        if (projectStatsRepository.hasTimesheetEntries(id)) {
            throw new ConflictException("Cannot delete project: it has logged hours; set its status to COMPLETED instead");
        }

        ProjectResponse before = convertToResponse(project);
        projectMemberRepository.deleteByProjectId(id);
        projectRepository.delete(project);
        auditService.log(AuditConstants.DELETE, AuditConstants.ENTITY_PROJECT, id, null,
                "Project deleted: " + before.name(), before, null);
    }

    @Override
    public ProjectMemberResponse addMember(String projectId, ProjectMemberRequest request) {
        ScopeContext scope = scopeService.currentScope();
        Project project = findManageableOrThrow(scope, projectId);
        String userId = request.getUserId().strip();

        AppUser user = validateStaff(scope, userId, "Member");
        if (projectMemberRepository.existsById(new ProjectMemberId(projectId, userId))) {
            throw new ConflictException("User is already a member of this project");
        }
        return saveNewMember(scope, project, user, request.getRole().strip(), request.getPlannedHoursWeek());
    }

    @Override
    public void addAssignee(String projectId, String userId) {
        ScopeContext scope = scopeService.currentScope();
        // Locked even for a member, so they can't be removed while the task is being assigned to them
        Project project = projectRepository.findByIdForUpdate(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));
        AppUser user = validateStaff(scope, userId, "Assignee");
        if (!projectMemberRepository.existsById(new ProjectMemberId(projectId, userId))) {
            saveNewMember(scope, project, user, DEFAULT_ROLE, ASSIGNEE_PLANNED_HOURS_WEEK);
        }
    }

    private ProjectMemberResponse saveNewMember(ScopeContext scope, Project project, AppUser user, String role,
            Short plannedHoursWeek) {
        ProjectMember member = projectMemberRepository.save(new ProjectMember(
                project.getId(), user.getId(), role, plannedHoursWeek, scope.userId()));

        ProjectMemberResponse response = convertToMemberResponse(project, member, user);
        auditService.log(AuditConstants.CREATE, AuditConstants.ENTITY_PROJECT_MEMBER,
                memberKey(project.getId(), user.getId()), user.getId(),
                response.fullName() + " added to project " + project.getName(), null, response);
        return response;
    }

    @Override
    public ProjectMemberResponse updateMember(String projectId, String userId, ProjectMemberUpdateRequest request) {
        ScopeContext scope = scopeService.currentScope();
        Project project = findManageableOrThrow(scope, projectId);
        ProjectMember member = findMemberOrThrow(projectId, userId);
        AppUser user = appUserRepository.findById(userId).orElse(null);

        ProjectMemberResponse before = convertToMemberResponse(project, member, user);
        member.setRole(request.getRole().strip());
        member.setPlannedHoursWeek(request.getPlannedHoursWeek());

        ProjectMemberResponse after = convertToMemberResponse(project, projectMemberRepository.save(member), user);
        auditService.log(AuditConstants.UPDATE, AuditConstants.ENTITY_PROJECT_MEMBER, memberKey(projectId, userId),
                userId, after.fullName() + " updated on project " + project.getName(), before, after);
        return after;
    }

    @Override
    public void removeMember(String projectId, String userId) {
        ScopeContext scope = scopeService.currentScope();
        Project project = findManageableOrThrow(scope, projectId);
        ProjectMember member = findMemberOrThrow(projectId, userId);

        if (userId.equals(project.getLeadId())) {
            throw new BusinessRuleException("Cannot remove the project lead; change the lead first");
        }
        int openTasks = projectStatsRepository.countOpenTasks(projectId, userId);
        if (openTasks > 0) {
            throw new ConflictException("Cannot remove member: they have " + openTasks
                    + " open task(s) on this project; reassign them first");
        }

        ProjectMemberResponse before = convertToMemberResponse(
                project, member, appUserRepository.findById(userId).orElse(null));
        projectMemberRepository.delete(member);
        auditService.log(AuditConstants.DELETE, AuditConstants.ENTITY_PROJECT_MEMBER, memberKey(projectId, userId),
                userId, before.fullName() + " removed from project " + project.getName(), before, null);
    }

    // ---- access ----

    private Project findManageableOrThrow(ScopeContext scope, String id) {
        Project project = projectRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project", id));
        requireVisible(scope, project);
        requireManagePermission(scope);
        requireManageable(scope, project.getCoeLabId(), project.getLeadId());
        return project;
    }

    /** Same rule as {@link ProjectRepository#findWithFilters}; out of scope is 404 (AUTH-04). */
    private boolean isVisible(ScopeContext scope, Project project) {
        return scope.managesAllProjects()
                || (scope.wholeCoeLabId() != null && scope.wholeCoeLabId().equals(project.getCoeLabId()))
                || scopeService.canAccessUser(scope, project.getLeadId())
                || projectMemberRepository.existsByProjectIdAndUserIdIn(project.getId(), scope.visibleUserIds());
    }

    private void requireVisible(ScopeContext scope, Project project) {
        scopeService.assertInScope(isVisible(scope, project), "Project", project.getId());
    }

    private void requireManagePermission(ScopeContext scope) {
        if (!scopeService.hasPermission(scope, PERMISSION_MANAGE_PROJECTS)) {
            throw new AccessDeniedException("Missing permission: " + PERMISSION_MANAGE_PROJECTS);
        }
    }

    /** CEO, COO and CTO: any project. Others: their own CoE lab's, or one without a lab if they can see its lead. */
    private void requireManageable(ScopeContext scope, String coeLabId, String leadId) {
        requireCoeLabAccess(scope, coeLabId);
        if (coeLabId == null && !scope.managesAllProjects() && !scopeService.canAccessUser(scope, leadId)) {
            throw new AccessDeniedException("Cannot manage projects outside your scope");
        }
    }

    private void requireCoeLabAccess(ScopeContext scope, String coeLabId) {
        if (coeLabId != null && !scope.managesAllProjects() && !coeLabId.equals(scope.coeLabId())) {
            throw new AccessDeniedException("Cannot manage projects outside your CoE lab");
        }
    }

    // ---- validation ----

    private AppUser validateStaff(ScopeContext scope, String userId, String label) {
        scopeService.assertCanAccessUser(scope, userId);
        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
        if (!STATUS_ACTIVE.equals(user.getStatus())) {
            throw new BusinessRuleException(label + " must be ACTIVE");
        }
        if (AppConstants.NOT_STAFFABLE_ROLES.contains(user.getDesignationCode().toUpperCase(Locale.ROOT))) {
            throw new BusinessRuleException(label + " must be a CoE Lab Head or below");
        }
        return user;
    }

    private void validateCoeLabExists(String coeLabId) {
        if (coeLabId != null && !coeLabRepository.existsById(coeLabId)) {
            throw new ResourceNotFoundException("CoeLab", coeLabId);
        }
    }

    private static void validateDates(ProjectRequest request) {
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new BusinessRuleException("End date cannot be before the start date");
        }
    }

    // The list uses an @Query method, where an unknown sort field would be a 500. Resolving it here throws
    // PropertyReferenceException, which the handler turns into 400.
    private static Pageable withValidatedSort(Pageable pageable) {
        Sort sort = pageable.getSort().isUnsorted()
                ? Sort.by("name")
                : Sort.by(pageable.getSort().stream()
                        .map(order -> order.withProperty(
                                PropertyPath.from(order.getProperty(), Project.class).toDotPath()))
                        .toList());
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    private ProjectMember findMemberOrThrow(String projectId, String userId) {
        return projectMemberRepository.findById(new ProjectMemberId(projectId, userId))
                .orElseThrow(() -> new ResourceNotFoundException("Project member", userId));
    }

    // ---- mapping ----

    private static void mapRequestToEntity(ProjectRequest request, Project project,
            String name, String coeLabId, String leadId) {
        project.setName(name);
        project.setCoeLabId(coeLabId);
        project.setLeadId(leadId);
        project.setStartDate(request.getStartDate());
        project.setEndDate(request.getEndDate());
        project.setDescription(normalizeOptional(request.getDescription()));
        if (request.getType() != null) {
            project.setType(request.getType());
        }
        if (request.getStatus() != null) {
            project.setStatus(request.getStatus());
        }
    }

    private void addLeadAsMember(Project project, ProjectRequest request, ScopeContext scope) {
        Short hours = request.getLeadPlannedHoursWeek();
        projectMemberRepository.save(new ProjectMember(project.getId(), project.getLeadId(), LEAD_ROLE,
                hours != null ? hours : DEFAULT_PLANNED_HOURS_WEEK, scope.userId()));
    }

    private void moveLeadRole(Project project, String oldLeadId, ProjectRequest request, ScopeContext scope) {
        projectMemberRepository.findById(new ProjectMemberId(project.getId(), oldLeadId))
                .filter(member -> LEAD_ROLE.equals(member.getRole()))
                .ifPresent(member -> member.setRole(DEFAULT_ROLE));
        projectMemberRepository.findById(new ProjectMemberId(project.getId(), project.getLeadId()))
                .ifPresentOrElse(member -> member.setRole(LEAD_ROLE), () -> addLeadAsMember(project, request, scope));
    }

    private void auditRoleChange(ProjectResponse before, ProjectResponse after, String userId) {
        ProjectMemberResponse old = findMember(before, userId);
        ProjectMemberResponse current = findMember(after, userId);
        if (current == null || (old != null && old.role().equals(current.role()))) {
            return;
        }
        auditService.log(old == null ? AuditConstants.CREATE : AuditConstants.UPDATE,
                AuditConstants.ENTITY_PROJECT_MEMBER, memberKey(after.id(), userId), userId,
                current.fullName() + (old == null ? " added to project " : " updated on project ") + after.name(),
                old, current);
    }

    private static ProjectMemberResponse findMember(ProjectResponse project, String userId) {
        return project.members().stream().filter(m -> m.userId().equals(userId)).findFirst().orElse(null);
    }

    private ProjectResponse convertToResponse(Project project) {
        return convertToResponses(List.of(project)).get(project.getId());
    }

    // Loads members, people and labs for the whole page at once to avoid N+1.
    private Map<String, ProjectResponse> convertToResponses(List<Project> projects) {
        if (projects.isEmpty()) {
            return Map.of();
        }
        Map<String, List<ProjectMember>> membersByProject = projectMemberRepository
                .findByProjectIdIn(projects.stream().map(Project::getId).toList()).stream()
                .collect(Collectors.groupingBy(ProjectMember::getProjectId));

        Set<String> userIds = new HashSet<>();
        projects.forEach(p -> userIds.add(p.getLeadId()));
        membersByProject.values().forEach(members -> members.forEach(m -> userIds.add(m.getUserId())));
        Map<String, AppUser> users = appUserRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(AppUser::getId, u -> u));

        Set<String> labIds = projects.stream().map(Project::getCoeLabId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<String, String> labNames = labIds.isEmpty() ? Map.of() : coeLabRepository.findAllById(labIds).stream()
                .collect(Collectors.toMap(CoeLab::getId, CoeLab::getName));

        return projects.stream().collect(Collectors.toMap(Project::getId, p -> convertToResponse(
                p, membersByProject.getOrDefault(p.getId(), List.of()), users, labNames)));
    }

    private static ProjectResponse convertToResponse(Project p, List<ProjectMember> projectMembers,
            Map<String, AppUser> users, Map<String, String> labNames) {
        // The lead first, then by name
        List<ProjectMemberResponse> members = projectMembers.stream()
                .map(m -> convertToMemberResponse(p, m, users.get(m.getUserId())))
                .sorted(Comparator.comparing(ProjectMemberResponse::lead).reversed()
                        .thenComparing(ProjectMemberResponse::fullName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
        AppUser lead = users.get(p.getLeadId());
        return new ProjectResponse(
                p.getId(), p.getName(), p.getType(), p.getCoeLabId(),
                p.getCoeLabId() != null ? labNames.get(p.getCoeLabId()) : null,
                p.getLeadId(), lead != null ? lead.getFullName() : null,
                p.getStatus(), p.getStartDate(), p.getEndDate(), p.getDescription(),
                members.stream().mapToInt(ProjectMemberResponse::plannedHoursWeek).sum(),
                members, p.getCreatedBy(), p.getCreatedAt(), p.getUpdatedAt(), p.getVersion());
    }

    private static ProjectMemberResponse convertToMemberResponse(Project project, ProjectMember member, AppUser user) {
        return new ProjectMemberResponse(
                member.getUserId(),
                user != null ? user.getFullName() : null,
                user != null ? user.getDesignationCode() : null,
                user != null ? user.getLocationId() : null,
                member.getRole(),
                member.getPlannedHoursWeek(),
                member.getUserId().equals(project.getLeadId()),
                member.getAddedAt());
    }

    private static String memberKey(String projectId, String userId) {
        return projectId + "/" + userId;
    }

    private static String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
