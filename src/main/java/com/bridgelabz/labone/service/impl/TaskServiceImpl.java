package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.constant.AuditConstants;
import com.bridgelabz.labone.dto.request.TaskAssignmentRequest;
import com.bridgelabz.labone.dto.request.TaskRequest;
import com.bridgelabz.labone.dto.request.TaskStatusRequest;
import com.bridgelabz.labone.dto.request.TaskUpdateRequest;
import com.bridgelabz.labone.dto.response.ProjectAccess;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.dto.response.TaskCandidateResponse;
import com.bridgelabz.labone.dto.response.TaskDetailResponse;
import com.bridgelabz.labone.dto.response.TaskHistoryResponse;
import com.bridgelabz.labone.dto.response.TaskResponse;
import com.bridgelabz.labone.entity.Skill;
import com.bridgelabz.labone.entity.Task;
import com.bridgelabz.labone.entity.TaskStatusHistory;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.SkillRepository;
import com.bridgelabz.labone.repository.TaskCandidateRepository;
import com.bridgelabz.labone.repository.TaskRepository;
import com.bridgelabz.labone.repository.TaskRepository.TaskMinutes;
import com.bridgelabz.labone.repository.TaskStatusHistoryRepository;
import com.bridgelabz.labone.service.AppUserService;
import com.bridgelabz.labone.service.AuditService;
import com.bridgelabz.labone.service.ProjectService;
import com.bridgelabz.labone.service.ScopeService;
import com.bridgelabz.labone.service.TaskService;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.core.TypeInformation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Transactional
public class TaskServiceImpl implements TaskService {

    private static final String PERMISSION_ADD_TASKS = "ADD_TASKS";
    private static final String PERMISSION_ASSIGN_TASKS = "ASSIGN_TASKS";
    private static final String PERMISSION_UPDATE_TASK_STATUS = "UPDATE_TASK_STATUS";
    private static final String PERMISSION_REVIEW_TASKS = "REVIEW_TASKS";
    private static final String SCOPE_OWN = "OWN";
    private static final String SCOPE_TEAM_AND_LED_PROJECTS = "TEAM_AND_LED_PROJECTS";

    private static final String STATUS_BLOCKED = "BLOCKED";
    private static final String STATUS_IN_REVIEW = "IN_REVIEW";
    private static final String STATUS_DONE = "DONE";
    private static final String SOURCE_MANUAL = "MANUAL";

    // ?sort= name to entity field
    private static final Map<String, String> SORT_FIELDS = Map.of(
            "title", "title",
            "status", "status",
            "priority", "priorityRank",
            "startDate", "startDate",
            "dueDate", "dueDate",
            "estimateHours", "estimateHours",
            "createdAt", "createdAt",
            "updatedAt", "updatedAt");

    private final TaskRepository taskRepository;
    private final TaskStatusHistoryRepository historyRepository;
    private final TaskCandidateRepository candidateRepository;
    private final SkillRepository skillRepository;
    private final ProjectService projectService;
    private final AppUserService appUserService;
    private final ScopeService scopeService;
    private final AuditService auditService;
    private final Clock clock;

    public TaskServiceImpl(
            TaskRepository taskRepository,
            TaskStatusHistoryRepository historyRepository,
            TaskCandidateRepository candidateRepository,
            SkillRepository skillRepository,
            ProjectService projectService,
            AppUserService appUserService,
            ScopeService scopeService,
            AuditService auditService,
            Clock clock) {
        this.taskRepository = taskRepository;
        this.historyRepository = historyRepository;
        this.candidateRepository = candidateRepository;
        this.skillRepository = skillRepository;
        this.projectService = projectService;
        this.appUserService = appUserService;
        this.scopeService = scopeService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Override
    public TaskResponse createTask(String projectId, TaskRequest request) {
        ScopeContext scope = scopeService.currentScope();
        ProjectAccess project = findProjectOrThrow(projectId);
        requireCanManageTasks(scope, project, PERMISSION_ADD_TASKS);
        validateDates(request.getStartDate(), request.getDueDate());

        Task task = new Task();
        task.setProjectId(projectId);
        task.setCreatedBy(scope.userId());
        mapRequestToEntity(request, task);
        task = taskRepository.saveAndFlush(task);
        historyRepository.save(new TaskStatusHistory(
                task.getId(), null, task.getStatus(), SOURCE_MANUAL, null, scope.userId()));

        TaskResponse response = convertToResponse(task);
        auditService.log(AuditConstants.CREATE, AuditConstants.ENTITY_TASK, task.getId(), null,
                "Task created in project " + project.name() + ": " + task.getTitle(), null, response);
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TaskResponse> getAllTasks(String q, String projectId, String assigneeId, String status,
            boolean overdue, boolean unassigned, Pageable pageable) {
        ScopeContext scope = scopeService.currentScope();
        return findTasks(scope, scope.managesAllProjects(), q, projectId, assigneeId, status, overdue, unassigned,
                pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TaskResponse> getProjectTasks(String projectId, String q, String assigneeId, String status,
            boolean overdue, boolean unassigned, Pageable pageable) {
        ScopeContext scope = scopeService.currentScope();
        findProjectOrThrow(projectId);
        return findTasks(scope, true, q, projectId, assigneeId, status, overdue, unassigned, pageable);
    }

    private Page<TaskResponse> findTasks(ScopeContext scope, boolean allTasks, String q, String projectId,
            String assigneeId, String status, boolean overdue, boolean unassigned, Pageable pageable) {
        Page<Task> page = taskRepository.findWithFilters(
                normalizeOptional(q), normalizeOptional(projectId), normalizeOptional(assigneeId),
                normalizeOptional(status), overdue, unassigned, today(),
                allTasks, SCOPE_OWN.equals(scope.scopeLevel()), scope.wholeCoeLabId(),
                allTasks ? List.of("") : scope.visibleUserIds(), withSortFields(pageable));

        Map<String, TaskResponse> responses = convertToResponses(page.getContent());
        return page.map(task -> responses.get(task.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public TaskDetailResponse getTaskById(String id) {
        ScopeContext scope = scopeService.currentScope();
        Task task = taskRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Task", id));
        requireVisible(scope, task);

        List<TaskStatusHistory> history = historyRepository.findByTaskIdOrderByChangedAtAscIdAsc(id);
        Map<String, String> names = appUserService.getFullNames(history.stream()
                .map(TaskStatusHistory::getChangedBy).filter(Objects::nonNull).collect(Collectors.toSet()));
        return new TaskDetailResponse(convertToResponse(task), history.stream()
                .map(h -> new TaskHistoryResponse(h.getFromStatus(), h.getToStatus(), h.getSource(), h.getNote(),
                        h.getChangedBy(), nameOf(names, h.getChangedBy()), h.getChangedAt()))
                .toList());
    }

    @Override
    public TaskResponse updateTask(String id, TaskUpdateRequest request) {
        ScopeContext scope = scopeService.currentScope();
        Task task = findEditableOrThrow(scope, id);
        requireVersion(task, request.getVersion());
        validateDates(request.getStartDate(), request.getDueDate());

        TaskResponse before = convertToResponse(task);
        mapRequestToEntity(request, task);
        // Flushed so the response already has the new updatedAt and version.
        TaskResponse after = convertToResponse(taskRepository.saveAndFlush(task));
        auditService.log(AuditConstants.UPDATE, AuditConstants.ENTITY_TASK, id, task.getAssigneeId(),
                "Task updated: " + after.title(), before, after);
        return after;
    }

    @Override
    public void deleteTask(String id) {
        ScopeContext scope = scopeService.currentScope();
        Task task = findEditableOrThrow(scope, id);
        if (!taskRepository.findLoggedMinutes(List.of(id)).isEmpty()) {
            throw new ConflictException("Cannot delete task: hours are logged on it");
        }

        TaskResponse before = convertToResponse(task);
        historyRepository.deleteByTaskId(id);
        taskRepository.delete(task);
        auditService.log(AuditConstants.DELETE, AuditConstants.ENTITY_TASK, id, before.assigneeId(),
                "Task deleted: " + before.title(), before, null);
    }

    @Override
    public TaskResponse updateStatus(String id, TaskStatusRequest request) {
        ScopeContext scope = scopeService.currentScope();
        Task task = findForUpdateOrThrow(scope, id);
        requireCanUpdateStatus(scope, task);
        if (STATUS_DONE.equals(request.status())) {
            requirePermission(scope, PERMISSION_REVIEW_TASKS);
        }

        String from = task.getStatus();
        String to = request.status();
        String reason = normalizeOptional(request.reason());
        validateMove(task, to, reason);

        TaskResponse before = convertToResponse(task);
        task.setStatus(to);
        task.setBlockedReason(STATUS_BLOCKED.equals(to) ? reason : null);
        task.setCompletedOn(STATUS_DONE.equals(to) ? today() : null);
        TaskResponse after = convertToResponse(taskRepository.saveAndFlush(task));
        historyRepository.save(new TaskStatusHistory(id, from, to, SOURCE_MANUAL, reason, scope.userId()));
        auditService.log(AuditConstants.UPDATE_STATUS, AuditConstants.ENTITY_TASK, id, task.getAssigneeId(),
                "Task status changed from " + from + " to " + to + ": " + after.title(), before, after);
        return after;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TaskCandidateResponse> getCandidates(String id, String q, Pageable pageable) {
        ScopeContext scope = scopeService.currentScope();
        Task task = taskRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Task", id));
        requireVisible(scope, task);
        requireCanManageTasks(scope, findProject(task).orElse(null), PERMISSION_ASSIGN_TASKS);
        return candidateRepository.findCandidates(scope, id, task.getProjectId(), normalizeOptional(q), pageable);
    }

    @Override
    public TaskResponse assignTask(String id, TaskAssignmentRequest request) {
        ScopeContext scope = scopeService.currentScope();
        Task task = findForUpdateOrThrow(scope, id);
        requireCanManageTasks(scope, findProject(task).orElse(null), PERMISSION_ASSIGN_TASKS);
        requireVersion(task, request.version());
        validateDates(request.startDate(), request.dueDate());
        if (STATUS_DONE.equals(task.getStatus())) {
            throw new BusinessRuleException("A task that is DONE can't be assigned");
        }
        if (task.getProjectId() == null) {
            throw new BusinessRuleException("The task has no project");
        }

        String from = task.getAssigneeId();
        String to = request.assigneeId().strip();
        boolean changed = !to.equals(from);
        if (changed && from != null) {
            if (!scopeService.canAccessUser(scope, from)) {
                throw new AccessDeniedException("The task is assigned to someone outside your scope");
            }
            requireRankedBelow(scope, from, "The current assignee");
        }
        requireRankedBelow(scope, to, "The assignee");
        projectService.addAssignee(task.getProjectId(), to);

        TaskResponse before = convertToResponse(task);
        if (changed) {
            task.setAssigneeId(to);
            task.setAssignedBy(scope.userId());
            task.setAssignedAt(clock.instant());
        }
        task.setStartDate(request.startDate());
        task.setDueDate(request.dueDate());
        task.setPriority(request.priority());
        TaskResponse after = convertToResponse(taskRepository.saveAndFlush(task));
        auditService.log(AuditConstants.ASSIGN, AuditConstants.ENTITY_TASK, id, to,
                "Task " + (from != null && changed ? "reassigned" : "assigned") + " to " + after.assigneeName() + ": "
                        + after.title(), before, after);
        return after;
    }

    /** 404 when the user is out of scope, 422 when they rank at or above the caller (requirements section 2). */
    private void requireRankedBelow(ScopeContext scope, String userId, String label) {
        if (!scopeService.canActOnRank(scope, appUserService.getAppUserById(userId).getDesignationCode())) {
            throw new BusinessRuleException(label + " must be ranked below you");
        }
    }

    // ---- access ----

    private ProjectAccess findProjectOrThrow(String projectId) {
        return projectService.findVisibleProject(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));
    }

    private Task findForUpdateOrThrow(ScopeContext scope, String id) {
        Task task = taskRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task", id));
        requireVisible(scope, task);
        return task;
    }

    private Task findEditableOrThrow(ScopeContext scope, String id) {
        Task task = findForUpdateOrThrow(scope, id);
        requireCanManageTasks(scope, findProject(task).orElse(null), PERMISSION_ADD_TASKS);
        return task;
    }

    /** Out of scope is 404 (AUTH-04). */
    private void requireVisible(ScopeContext scope, Task task) {
        boolean visible = scope.managesAllProjects()
                || scopeService.canAccessUser(scope, task.getAssigneeId())
                || findProject(task).isPresent();
        scopeService.assertInScope(visible, "Task", task.getId());
    }

    private Optional<ProjectAccess> findProject(Task task) {
        return task.getProjectId() == null ? Optional.empty() : projectService.findVisibleProject(task.getProjectId());
    }

    /**
     * Module Leads add and assign tasks in projects they lead or are a member of; the designations above them in any project they
     * can see (requirements §2). {@code project} is null when the caller sees the task only through its assignee.
     */
    private void requireCanManageTasks(ScopeContext scope, ProjectAccess project, String permission) {
        requirePermission(scope, permission);
        if (scope.managesAllProjects()) {
            return;
        }
        if (project == null || (SCOPE_TEAM_AND_LED_PROJECTS.equals(scope.scopeLevel()) && !project.leadOrMember())) {
            throw new AccessDeniedException("Cannot manage tasks of this project");
        }
    }

    /** Engineers change their own tasks, Module Leads their team's, everyone above any task they can see. */
    private void requireCanUpdateStatus(ScopeContext scope, Task task) {
        requirePermission(scope, PERMISSION_UPDATE_TASK_STATUS);
        boolean ownOrTeamOnly = SCOPE_OWN.equals(scope.scopeLevel())
                || SCOPE_TEAM_AND_LED_PROJECTS.equals(scope.scopeLevel());
        // An unassigned task goes on to the 422 that explains it, for those who may assign it
        boolean unassignedForLead = task.getAssigneeId() == null && !SCOPE_OWN.equals(scope.scopeLevel());
        if (ownOrTeamOnly && !unassignedForLead && !scopeService.canAccessUser(scope, task.getAssigneeId())) {
            throw new AccessDeniedException("Cannot change the status of this task");
        }
    }

    private void requirePermission(ScopeContext scope, String permission) {
        if (!scopeService.hasPermission(scope, permission)) {
            throw new AccessDeniedException("Missing permission: " + permission);
        }
    }

    // ---- validation ----

    private static void validateMove(Task task, String to, String reason) {
        String from = task.getStatus();
        if (task.getAssigneeId() == null) {
            throw new BusinessRuleException("Assign the task before changing its status");
        }
        if (STATUS_DONE.equals(from)) {
            throw new BusinessRuleException("The task is DONE; its status can't change any more");
        }
        if (STATUS_IN_REVIEW.equals(from) && !STATUS_DONE.equals(to)) {
            throw new BusinessRuleException("The task is IN_REVIEW; only a review can return it");
        }
        if (STATUS_BLOCKED.equals(to) && reason == null) {
            throw new BusinessRuleException("A reason is required to block a task");
        }
        // Blocked to Blocked is how the reason is corrected
        if (from.equals(to) && !(STATUS_BLOCKED.equals(to) && !reason.equals(task.getBlockedReason()))) {
            throw new BusinessRuleException("The task is already " + to);
        }
    }

    private static void requireVersion(Task task, int version) {
        if (version != task.getVersion()) {
            throw new ConflictException("The task was changed by someone else; reload and try again");
        }
    }

    private static void validateDates(LocalDate startDate, LocalDate dueDate) {
        if (startDate != null && dueDate.isBefore(startDate)) {
            throw new BusinessRuleException("Due date cannot be before the start date");
        }
    }

    private Set<Skill> findSkills(List<String> names) {
        Set<Skill> skills = new HashSet<>();
        for (String name : names) {
            skills.add(skillRepository.findByNameIgnoreCase(name.strip())
                    .orElseThrow(() -> new BusinessRuleException("Unknown skill: " + name.strip())));
        }
        return skills;
    }

    private static Pageable withSortFields(Pageable pageable) {
        Sort sort = pageable.getSort().isUnsorted()
                ? Sort.by("dueDate")
                : Sort.by(pageable.getSort().stream().map(order -> {
                    String field = SORT_FIELDS.get(order.getProperty());
                    if (field == null) {
                        throw new PropertyReferenceException(
                                order.getProperty(), TypeInformation.of(Task.class), List.of());
                    }
                    return order.withProperty(field);
                }).toList());
        // Many tasks share a due date or status; without a last tie-breaker pages could repeat or skip tasks
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort.and(Sort.by("id")));
    }

    // ---- mapping ----

    private void mapRequestToEntity(TaskRequest request, Task task) {
        // Looked up before anything changes: a query could flush a half-done update and raise the version twice
        Set<Skill> skills = request.getSkills() == null ? null : findSkills(request.getSkills());
        if (skills != null) {
            task.getSkills().retainAll(skills);
            task.getSkills().addAll(skills);
        }
        task.setTitle(request.getTitle());
        task.setDescription(normalizeOptional(request.getDescription()));
        task.setStartDate(request.getStartDate());
        task.setDueDate(request.getDueDate());
        if (request.getEstimateHours() != null) {
            task.setEstimateHours(request.getEstimateHours());
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        }
    }

    private TaskResponse convertToResponse(Task task) {
        return convertToResponses(List.of(task)).get(task.getId());
    }

    // Loads names and logged time for the whole page at once to avoid N+1.
    private Map<String, TaskResponse> convertToResponses(Collection<Task> tasks) {
        if (tasks.isEmpty()) {
            return Map.of();
        }
        Map<String, String> projectNames = projectService.getProjectNames(tasks.stream()
                .map(Task::getProjectId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<String, String> userNames = appUserService.getFullNames(tasks.stream()
                .flatMap(t -> Stream.of(Optional.ofNullable(t.getAssigneeId()), Optional.ofNullable(t.getAssignedBy())))
                .flatMap(Optional::stream).collect(Collectors.toSet()));
        Map<String, Long> minutes = new HashMap<>();
        for (TaskMinutes row : taskRepository.findLoggedMinutes(tasks.stream().map(Task::getId).toList())) {
            minutes.put(row.getTaskId(), row.getMinutes());
        }
        LocalDate today = today();

        return tasks.stream().collect(Collectors.toMap(Task::getId, t -> new TaskResponse(
                t.getId(),
                t.getProjectId(),
                nameOf(projectNames, t.getProjectId()),
                t.getTitle(),
                t.getDescription(),
                t.getSkills().stream().map(Skill::getName).sorted(String.CASE_INSENSITIVE_ORDER).toList(),
                t.getAssigneeId(),
                nameOf(userNames, t.getAssigneeId()),
                t.getAssignedBy(),
                nameOf(userNames, t.getAssignedBy()),
                t.getAssignedAt(),
                t.getStatus(),
                t.getBlockedReason(),
                t.getPriority(),
                t.getStartDate(),
                t.getDueDate(),
                t.getCompletedOn(),
                t.getEstimateHours(),
                minutes.getOrDefault(t.getId(), 0L) / 60.0,
                !STATUS_DONE.equals(t.getStatus()) && t.getDueDate().isBefore(today),
                t.getCreatedBy(),
                t.getCreatedAt(),
                t.getUpdatedAt(),
                t.getVersion())));
    }

    // Map.of() refuses a null key
    private static String nameOf(Map<String, String> names, String id) {
        return id == null ? null : names.get(id);
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(AppConstants.ZONE_IST));
    }

    private static String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
