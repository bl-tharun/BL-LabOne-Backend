package com.bridgelabz.labone.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.bridgelabz.labone.constant.AuditConstants;
import com.bridgelabz.labone.dto.request.TaskAssignmentRequest;
import com.bridgelabz.labone.dto.request.TaskStatusRequest;
import com.bridgelabz.labone.dto.request.TaskUpdateRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.ProjectAccess;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.dto.response.TaskCandidateResponse;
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
import com.bridgelabz.labone.service.impl.TaskServiceImpl;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    private static final String TASK_ID = "task-1";
    private static final String PROJECT_ID = "project-1";
    private static final String ENGINEER = "engineer-1";
    private static final String OTHER = "engineer-2";

    // 20:00 UTC on the 20th is already the 21st in IST
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-20T20:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY_IST = LocalDate.of(2026, 12, 21);

    @Mock TaskRepository taskRepository;
    @Mock TaskStatusHistoryRepository historyRepository;
    @Mock TaskCandidateRepository candidateRepository;
    @Mock SkillRepository skillRepository;
    @Mock ProjectService projectService;
    @Mock AppUserService appUserService;
    @Mock ScopeService scopeService;
    @Mock AuditService auditService;

    private TaskServiceImpl service;
    private Task task;

    @BeforeEach
    void setUp() {
        service = new TaskServiceImpl(taskRepository, historyRepository, candidateRepository, skillRepository,
                projectService, appUserService, scopeService, auditService, CLOCK);

        task = new Task();
        task.setId(TASK_ID);
        task.setProjectId(PROJECT_ID);
        task.setTitle("Build login");
        task.setAssigneeId(ENGINEER);
        task.setDueDate(TODAY_IST);

        lenient().when(taskRepository.findByIdForUpdate(TASK_ID)).thenReturn(Optional.of(task));
        lenient().when(taskRepository.saveAndFlush(any())).thenAnswer(inv -> {
            Task saved = inv.getArgument(0);
            saved.setId(TASK_ID);
            return saved;
        });
        lenient().when(projectService.getProjectNames(any())).thenReturn(Map.of(PROJECT_ID, "SupportIQ"));
        lenient().when(appUserService.getFullNames(any())).thenReturn(Map.of(ENGINEER, "Esha Engineer"));
        projectVisible(true);
    }

    // ---- create ----

    @Test
    void create_startsUnassignedInTodo_withDefaultsHistoryAndAudit() {
        callerIs("ENG_LEAD", "REPORTING_LINE", Set.of("caller"));

        TaskResponse response = service.createTask(PROJECT_ID, request("  Build login "));

        assertThat(response.title()).isEqualTo("Build login");
        assertThat(response.status()).isEqualTo("TODO");
        assertThat(response.priority()).isEqualTo("MEDIUM");
        assertThat(response.estimateHours()).isEqualByComparingTo("4");
        assertThat(response.assigneeId()).isNull();
        assertThat(response.projectName()).isEqualTo("SupportIQ");
        assertThat(response.createdBy()).isEqualTo("caller");
        TaskStatusHistory history = savedHistory();
        assertThat(history.getFromStatus()).isNull();
        assertThat(history.getToStatus()).isEqualTo("TODO");
        verify(auditService).log(eq(AuditConstants.CREATE), eq(AuditConstants.ENTITY_TASK), eq(TASK_ID), isNull(),
                anyString(), isNull(), eq(response));
    }

    @Test
    void create_projectOutOfScope_is404() {
        callerIs("ENG_LEAD", "REPORTING_LINE", Set.of("caller"));
        when(projectService.findVisibleProject(PROJECT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createTask(PROJECT_ID, request("Build login")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void create_engineer_isForbidden() {
        engineer();

        assertThatThrownBy(() -> service.createTask(PROJECT_ID, request("Build login")))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(auditService);
    }

    @Test
    void create_moduleLead_onlyInProjectsTheyLeadOrStaff() {
        callerIs("MODULE_LEAD", "TEAM_AND_LED_PROJECTS", Set.of("caller", ENGINEER));

        projectVisible(false);
        assertThatThrownBy(() -> service.createTask(PROJECT_ID, request("Build login")))
                .isInstanceOf(AccessDeniedException.class);

        projectVisible(true);
        assertThat(service.createTask(PROJECT_ID, request("Build login")).id()).isEqualTo(TASK_ID);
    }

    @Test
    void create_dueBeforeStart_isRefused() {
        callerIs("CEO", "ORG", Set.of());
        TaskUpdateRequest request = request("Build login");
        request.setStartDate(TODAY_IST.plusDays(1));

        assertThatThrownBy(() -> service.createTask(PROJECT_ID, request)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void create_unknownSkill_isRefused() {
        callerIs("CEO", "ORG", Set.of());
        TaskUpdateRequest request = request("Build login");
        request.setSkills(List.of("Jva"));

        assertThatThrownBy(() -> service.createTask(PROJECT_ID, request))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Jva");
    }

    // ---- update and delete ----

    @Test
    void update_changesFieldsAndKeepsOmittedOnes() {
        callerIs("CEO", "ORG", Set.of());
        Skill java = new Skill("Java");
        task.getSkills().add(java);
        task.setPriority("HIGH");
        task.setEstimateHours(new BigDecimal("12.5"));

        TaskResponse response = service.updateTask(TASK_ID, request("Build sign-in"));

        assertThat(response.title()).isEqualTo("Build sign-in");
        assertThat(response.priority()).isEqualTo("HIGH");
        assertThat(response.estimateHours()).isEqualByComparingTo("12.5");
        assertThat(response.skills()).containsExactly("Java");
        verify(auditService).log(eq(AuditConstants.UPDATE), eq(AuditConstants.ENTITY_TASK), eq(TASK_ID), eq(ENGINEER),
                anyString(), any(), eq(response));
        verifyNoInteractions(historyRepository);
    }

    @Test
    void update_replacesSkills() {
        callerIs("CEO", "ORG", Set.of());
        Skill react = new Skill("React");
        task.getSkills().add(new Skill("Java"));
        when(skillRepository.findByNameIgnoreCase("react")).thenReturn(Optional.of(react));
        TaskUpdateRequest request = request("Build login");
        request.setSkills(List.of(" react "));

        assertThat(service.updateTask(TASK_ID, request).skills()).containsExactly("React");

        request.setSkills(List.of());
        assertThat(service.updateTask(TASK_ID, request).skills()).isEmpty();
    }

    @Test
    void update_staleVersion_isConflict() {
        callerIs("CEO", "ORG", Set.of());
        TaskUpdateRequest request = request("Build login");
        request.setVersion(3);

        assertThatThrownBy(() -> service.updateTask(TASK_ID, request)).isInstanceOf(ConflictException.class);
        verify(taskRepository, never()).saveAndFlush(any());
    }

    @Test
    void update_assigneeOfTheTask_isForbidden() {
        engineer();

        assertThatThrownBy(() -> service.updateTask(TASK_ID, request("Build login")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void outOfScopeTask_is404_forEveryAction() {
        callerIs("SE", "OWN", Set.of("caller"));
        when(projectService.findVisibleProject(PROJECT_ID)).thenReturn(Optional.empty());
        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> service.getTaskById(TASK_ID)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.updateTask(TASK_ID, request("Build login")))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.deleteTask(TASK_ID)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> move("IN_PROGRESS", null)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void delete_removesHistoryAndAudits_butNotOnceHoursAreLogged() {
        callerIs("CEO", "ORG", Set.of());

        service.deleteTask(TASK_ID);
        verify(historyRepository).deleteByTaskId(TASK_ID);
        verify(taskRepository).delete(task);
        verify(auditService).log(eq(AuditConstants.DELETE), eq(AuditConstants.ENTITY_TASK), eq(TASK_ID), eq(ENGINEER),
                anyString(), any(), isNull());

        when(taskRepository.findLoggedMinutes(List.of(TASK_ID))).thenReturn(List.of(minutes(30)));
        assertThatThrownBy(() -> service.deleteTask(TASK_ID)).isInstanceOf(ConflictException.class);
    }

    // ---- status ----

    @ParameterizedTest
    @CsvSource({
            "TODO,IN_PROGRESS", "TODO,BLOCKED", "TODO,IN_REVIEW",
            "IN_PROGRESS,TODO", "IN_PROGRESS,BLOCKED", "IN_PROGRESS,IN_REVIEW",
            "BLOCKED,TODO", "BLOCKED,IN_PROGRESS", "BLOCKED,IN_REVIEW"})
    void status_allowedMoves_writeHistoryAndAudit(String from, String to) {
        engineer();
        task.setStatus(from);

        TaskResponse response = move(to, "Waiting for access");

        assertThat(response.status()).isEqualTo(to);
        assertThat(response.blockedReason()).isEqualTo("BLOCKED".equals(to) ? "Waiting for access" : null);
        TaskStatusHistory history = savedHistory();
        assertThat(history.getFromStatus()).isEqualTo(from);
        assertThat(history.getToStatus()).isEqualTo(to);
        assertThat(history.getSource()).isEqualTo("MANUAL");
        assertThat(history.getNote()).isEqualTo("Waiting for access");
        assertThat(history.getChangedBy()).isEqualTo(ENGINEER);
        verify(auditService).log(eq(AuditConstants.UPDATE_STATUS), eq(AuditConstants.ENTITY_TASK), eq(TASK_ID),
                eq(ENGINEER), anyString(), any(), eq(response));
    }

    @ParameterizedTest
    @CsvSource({
            "TODO,TODO", "IN_REVIEW,IN_PROGRESS", "IN_REVIEW,IN_REVIEW",
            "DONE,TODO", "DONE,IN_PROGRESS", "DONE,DONE"})
    void status_otherMoves_areRefused(String from, String to) {
        callerIs("CEO", "ORG", Set.of());
        task.setStatus(from);

        assertThatThrownBy(() -> move(to, "Because")).isInstanceOf(BusinessRuleException.class);
        assertThat(task.getStatus()).isEqualTo(from);
        verifyNoInteractions(historyRepository, auditService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"TODO", "IN_PROGRESS", "BLOCKED", "IN_REVIEW"})
    void status_doneIsForManagersOnly_andSetsTheIstCompletionDate(String from) {
        task.setStatus(from);
        engineer();
        assertThatThrownBy(() -> move("DONE", null)).isInstanceOf(AccessDeniedException.class);
        assertThat(task.getStatus()).isEqualTo(from);

        callerIs("MODULE_LEAD", "TEAM_AND_LED_PROJECTS", Set.of("caller", ENGINEER));
        TaskResponse response = move("DONE", null);
        assertThat(response.status()).isEqualTo("DONE");
        assertThat(response.completedOn()).isEqualTo(TODAY_IST);
        assertThat(response.blockedReason()).isNull();
        assertThat(savedHistory().getFromStatus()).isEqualTo(from);
    }

    @Test
    void status_blockedNeedsAReason() {
        engineer();

        assertThatThrownBy(() -> move("BLOCKED", "  ")).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void status_blockedReasonCanBeCorrected() {
        engineer();
        task.setStatus("BLOCKED");
        task.setBlockedReason("No access");

        assertThat(move("BLOCKED", "No VPN access").blockedReason()).isEqualTo("No VPN access");
        assertThatThrownBy(() -> move("BLOCKED", "No VPN access")).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void status_unassignedTask_isRefused() {
        callerIs("MODULE_LEAD", "TEAM_AND_LED_PROJECTS", Set.of("caller"));
        task.setAssigneeId(null);

        assertThatThrownBy(() -> move("IN_PROGRESS", null))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Assign");
    }

    @Test
    void status_byRole() {
        // Sees the task through the project, but it is someone else's
        callerIs("SE", "OWN", Set.of("caller"));
        assertThatThrownBy(() -> move("IN_PROGRESS", null)).isInstanceOf(AccessDeniedException.class);
        callerIs("MODULE_LEAD", "TEAM_AND_LED_PROJECTS", Set.of("caller"));
        assertThatThrownBy(() -> move("IN_PROGRESS", null)).isInstanceOf(AccessDeniedException.class);

        callerIs("MODULE_LEAD", "TEAM_AND_LED_PROJECTS", Set.of("caller", ENGINEER));
        assertThat(move("IN_PROGRESS", null).status()).isEqualTo("IN_PROGRESS");
        callerIs("ENG_LEAD", "REPORTING_LINE", Set.of("caller"));
        assertThat(move("TODO", null).status()).isEqualTo("TODO");
    }

    // ---- assignment ----

    @Test
    void assign_setsOwnerDatesAndPriority_addsTheMemberAndAudits() {
        moduleLead();
        task.setAssigneeId(null);
        user(ENGINEER, "SE", true);

        TaskResponse response = assign(ENGINEER);

        assertThat(response.assigneeId()).isEqualTo(ENGINEER);
        assertThat(response.assigneeName()).isEqualTo("Esha Engineer");
        assertThat(response.assignedBy()).isEqualTo("caller");
        assertThat(response.assignedAt()).isEqualTo(CLOCK.instant());
        assertThat(response.startDate()).isEqualTo(TODAY_IST);
        assertThat(response.dueDate()).isEqualTo(TODAY_IST.plusDays(5));
        assertThat(response.priority()).isEqualTo("HIGH");
        assertThat(response.status()).isEqualTo("TODO");
        verify(projectService).addAssignee(PROJECT_ID, ENGINEER);
        verify(auditService).log(eq(AuditConstants.ASSIGN), eq(AuditConstants.ENTITY_TASK), eq(TASK_ID), eq(ENGINEER),
                startsWith("Task assigned"), any(), eq(response));
    }

    @Test
    void reassign_movesTheTaskAndKeepsItsStatus() {
        moduleLead();
        task.setStatus("BLOCKED");
        task.setBlockedReason("No access");
        user(ENGINEER, "SE", true);
        user(OTHER, "SE", true);

        TaskResponse response = assign(OTHER);

        assertThat(response.assigneeId()).isEqualTo(OTHER);
        assertThat(response.status()).isEqualTo("BLOCKED");
        assertThat(response.blockedReason()).isEqualTo("No access");
        verify(auditService).log(eq(AuditConstants.ASSIGN), eq(AuditConstants.ENTITY_TASK), eq(TASK_ID), eq(OTHER),
                startsWith("Task reassigned"), any(), eq(response));
    }

    @Test
    void assign_samePerson_changesDatesButNotWhoAssigned() {
        moduleLead();
        task.setAssignedBy("lead-0");
        user(ENGINEER, "SE", true);

        TaskResponse response = assign(ENGINEER);

        assertThat(response.assignedBy()).isEqualTo("lead-0");
        assertThat(response.assignedAt()).isNull();
        assertThat(response.dueDate()).isEqualTo(TODAY_IST.plusDays(5));
    }

    @Test
    void assign_assigneeRankedAtOrAboveTheCaller_isRefused() {
        moduleLead();
        task.setAssigneeId(null);
        user(OTHER, "MODULE_LEAD", false);

        assertThatThrownBy(() -> assign(OTHER)).isInstanceOf(BusinessRuleException.class);
        assertNotAssigned(null);
    }

    @Test
    void reassign_fromSomeoneRankedAtOrAboveTheCaller_isRefused() {
        moduleLead();
        user(ENGINEER, "ENG_LEAD", false);

        assertThatThrownBy(() -> assign(OTHER))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("current assignee");
        assertNotAssigned(ENGINEER);
    }

    @Test
    void reassign_fromSomeoneOutOfScope_isForbidden() {
        callerIs("MODULE_LEAD", "TEAM_AND_LED_PROJECTS", Set.of("caller", OTHER));

        assertThatThrownBy(() -> assign(OTHER)).isInstanceOf(AccessDeniedException.class);
        assertNotAssigned(ENGINEER);
    }

    @Test
    void assign_assigneeOutOfScope_is404() {
        moduleLead();
        task.setAssigneeId(null);
        when(appUserService.getAppUserById(OTHER)).thenThrow(new ResourceNotFoundException("User", OTHER));

        assertThatThrownBy(() -> assign(OTHER)).isInstanceOf(ResourceNotFoundException.class);
        assertNotAssigned(null);
    }

    @Test
    void assign_assigneeWhoCannotJoinTheProject_isRefused() {
        callerIs("CEO", "ORG", Set.of());
        task.setAssigneeId(null);
        user(OTHER, "COO", true);
        doThrow(new BusinessRuleException("Assignee must be a CoE Lab Head or below"))
                .when(projectService).addAssignee(PROJECT_ID, OTHER);

        assertThatThrownBy(() -> assign(OTHER)).isInstanceOf(BusinessRuleException.class);
        assertNotAssigned(null);
    }

    @Test
    void assign_taskOutOfScope_is404() {
        callerIs("ENG_LEAD", "REPORTING_LINE", Set.of("caller"));
        when(projectService.findVisibleProject(PROJECT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> assign(OTHER)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void assign_isForbiddenForEngineers_andForModuleLeadsNotOnTheProject() {
        engineer();
        assertThatThrownBy(() -> assign(OTHER)).isInstanceOf(AccessDeniedException.class);

        moduleLead();
        projectVisible(false);
        assertThatThrownBy(() -> assign(OTHER)).isInstanceOf(AccessDeniedException.class);
        assertNotAssigned(ENGINEER);
    }

    @Test
    void assign_staleVersion_isConflict() {
        moduleLead();

        assertThatThrownBy(() -> service.assignTask(TASK_ID,
                new TaskAssignmentRequest(OTHER, TODAY_IST, TODAY_IST, "HIGH", 3)))
                .isInstanceOf(ConflictException.class);
        assertNotAssigned(ENGINEER);
    }

    @Test
    void assign_dueBeforeStart_orDoneTask_isRefused() {
        moduleLead();
        assertThatThrownBy(() -> service.assignTask(TASK_ID,
                new TaskAssignmentRequest(OTHER, TODAY_IST, TODAY_IST.minusDays(1), "HIGH", 0)))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Due date");

        task.setStatus("DONE");
        assertThatThrownBy(() -> assign(OTHER))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("DONE");
        assertNotAssigned(ENGINEER);
    }

    // ---- candidates ----

    @Test
    void candidates_areLookedUpForTheTasksProjectInTheCallersScope() {
        moduleLead();
        ScopeContext scope = scopeService.currentScope();
        Pageable pageable = PageRequest.of(0, 25);
        Page<TaskCandidateResponse> page = new PageImpl<>(List.of(new TaskCandidateResponse(
                ENGINEER, "Esha Engineer", "SE", "Software Engineer", List.of("Java"), 40, 12, 28, true, 2)));
        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
        when(candidateRepository.findCandidates(scope, TASK_ID, PROJECT_ID, "esha", pageable)).thenReturn(page);

        assertThat(service.getCandidates(TASK_ID, " esha ", pageable)).isSameAs(page);
    }

    @Test
    void candidates_needTheSameAccessAsAssigning() {
        Pageable pageable = PageRequest.of(0, 25);
        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));

        engineer();
        assertThatThrownBy(() -> service.getCandidates(TASK_ID, null, pageable))
                .isInstanceOf(AccessDeniedException.class);
        moduleLead();
        projectVisible(false);
        assertThatThrownBy(() -> service.getCandidates(TASK_ID, null, pageable))
                .isInstanceOf(AccessDeniedException.class);
        callerIs("ENG_LEAD", "REPORTING_LINE", Set.of("caller"));
        when(projectService.findVisibleProject(PROJECT_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getCandidates(TASK_ID, null, pageable))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(candidateRepository);
    }

    // ---- lists ----

    @Test
    void list_engineerGetsOnlyAssignedTasks_managerTheWholeScope() {
        when(taskRepository.findWithFilters(any(), any(), any(), any(), anyBoolean(), anyBoolean(), any(),
                anyBoolean(), anyBoolean(), any(), any(), any())).thenReturn(new PageImpl<>(List.of()));

        engineer();
        service.getAllTasks(" ", null, null, "TODO", true, false, PageRequest.of(0, 25));
        verify(taskRepository).findWithFilters(isNull(), isNull(), isNull(), eq("TODO"), eq(true), eq(false),
                eq(TODAY_IST), eq(false), eq(true), isNull(), eq(Set.of(ENGINEER)), any());

        callerIs("COE_HEAD", "COE_LAB_AND_REPORTING_LINE", Set.of("caller"));
        service.getAllTasks("login", PROJECT_ID, ENGINEER, null, false, true, PageRequest.of(0, 25));
        verify(taskRepository).findWithFilters(eq("login"), eq(PROJECT_ID), eq(ENGINEER), isNull(), eq(false),
                eq(true), eq(TODAY_IST), eq(false), eq(false), eq("lab-1"), eq(Set.of("caller")), any());
    }

    @Test
    void projectTasks_needAVisibleProject() {
        engineer();
        when(projectService.findVisibleProject(PROJECT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getProjectTasks(PROJECT_ID, null, null, null, false, false,
                PageRequest.of(0, 25))).isInstanceOf(ResourceNotFoundException.class);
        verify(taskRepository, never()).findWithFilters(any(), any(), any(), any(), anyBoolean(), anyBoolean(), any(),
                anyBoolean(), anyBoolean(), any(), any(), any());
    }

    @Test
    void list_sortsByDueDateOrTheGivenField_andRefusesOthers() {
        callerIs("CEO", "ORG", Set.of());
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        when(taskRepository.findWithFilters(any(), any(), any(), any(), anyBoolean(), anyBoolean(), any(),
                anyBoolean(), anyBoolean(), any(), any(), pageable.capture())).thenReturn(new PageImpl<>(List.of()));

        listSorted(Sort.unsorted());
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by("dueDate", "id"));
        listSorted(Sort.by(Sort.Direction.DESC, "priority"));
        assertThat(pageable.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("priorityRank"), Sort.Order.asc("id")));
        assertThatThrownBy(() -> listSorted(Sort.by("skills"))).isInstanceOf(PropertyReferenceException.class);
    }

    @Test
    void response_hasLoggedHoursAndIsOverdueFromTheDayAfterTheDueDateInIst() {
        callerIs("CEO", "ORG", Set.of());
        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
        when(taskRepository.findLoggedMinutes(List.of(TASK_ID))).thenReturn(List.of(minutes(90)));

        TaskResponse dueToday = service.getTaskById(TASK_ID).task();
        assertThat(dueToday.loggedHours()).isEqualTo(1.5);
        assertThat(dueToday.assigneeName()).isEqualTo("Esha Engineer");
        assertThat(dueToday.overdue()).isFalse();

        task.setDueDate(TODAY_IST.minusDays(1));
        assertThat(service.getTaskById(TASK_ID).task().overdue()).isTrue();
        task.setStatus("DONE");
        assertThat(service.getTaskById(TASK_ID).task().overdue()).isFalse();
    }

    // ---- helpers ----

    private void moduleLead() {
        callerIs("MODULE_LEAD", "TEAM_AND_LED_PROJECTS", Set.of("caller", ENGINEER, OTHER));
    }

    private void user(String id, String designation, boolean rankedBelowCaller) {
        AppUserResponse user = new AppUserResponse();
        user.setId(id);
        user.setDesignationCode(designation);
        when(appUserService.getAppUserById(id)).thenReturn(user);
        lenient().when(scopeService.canActOnRank(any(), eq(designation))).thenReturn(rankedBelowCaller);
    }

    private TaskResponse assign(String assigneeId) {
        return service.assignTask(TASK_ID,
                new TaskAssignmentRequest(assigneeId, TODAY_IST, TODAY_IST.plusDays(5), "HIGH", 0));
    }

    private void assertNotAssigned(String assigneeId) {
        assertThat(task.getAssigneeId()).isEqualTo(assigneeId);
        verify(taskRepository, never()).saveAndFlush(any());
        verifyNoInteractions(auditService);
    }

    private void engineer() {
        callerIs(ENGINEER, "SE", "OWN", Set.of(ENGINEER));
    }

    private void callerIs(String designation, String scopeLevel, Set<String> visibleUserIds) {
        callerIs("caller", designation, scopeLevel, visibleUserIds);
    }

    private void callerIs(String userId, String designation, String scopeLevel, Set<String> visibleUserIds) {
        boolean orgWide = "ORG".equals(scopeLevel);
        Set<String> permissions = "OWN".equals(scopeLevel)
                ? Set.of("UPDATE_TASK_STATUS") : Set.of("ADD_TASKS", "ASSIGN_TASKS", "UPDATE_TASK_STATUS", "REVIEW_TASKS");
        ScopeContext scope = new ScopeContext(userId, designation, (short) 50, scopeLevel, permissions, null, "lab-1",
                orgWide, visibleUserIds, Set.of(), Set.of());
        lenient().when(scopeService.currentScope()).thenReturn(scope);
        lenient().when(scopeService.hasPermission(eq(scope), anyString()))
                .thenAnswer(inv -> permissions.contains(inv.<String>getArgument(1)));
        lenient().when(scopeService.canAccessUser(eq(scope), any())).thenAnswer(inv -> {
            String target = inv.getArgument(1);
            return target != null && (orgWide || visibleUserIds.contains(target));
        });
        lenient().doThrow(new ResourceNotFoundException("Task", TASK_ID))
                .when(scopeService).assertInScope(eq(false), anyString(), any());
    }

    private void projectVisible(boolean leadOrMember) {
        lenient().when(projectService.findVisibleProject(PROJECT_ID))
                .thenReturn(Optional.of(new ProjectAccess(PROJECT_ID, "SupportIQ", leadOrMember)));
    }

    private TaskResponse move(String status, String reason) {
        return service.updateStatus(TASK_ID, new TaskStatusRequest(status, reason));
    }

    private void listSorted(Sort sort) {
        service.getAllTasks(null, null, null, null, false, false, PageRequest.of(0, 25, sort));
    }

    private TaskStatusHistory savedHistory() {
        ArgumentCaptor<TaskStatusHistory> captor = ArgumentCaptor.forClass(TaskStatusHistory.class);
        verify(historyRepository).save(captor.capture());
        return captor.getValue();
    }

    private static TaskUpdateRequest request(String title) {
        TaskUpdateRequest request = new TaskUpdateRequest();
        request.setTitle(title);
        request.setDueDate(TODAY_IST);
        request.setVersion(0);
        return request;
    }

    private static TaskMinutes minutes(long minutes) {
        return new TaskMinutes() {
            @Override public String getTaskId() { return TASK_ID; }
            @Override public Long getMinutes() { return minutes; }
        };
    }
}
