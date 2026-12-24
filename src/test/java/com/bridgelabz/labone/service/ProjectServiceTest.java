package com.bridgelabz.labone.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.bridgelabz.labone.constant.AuditConstants;
import com.bridgelabz.labone.dto.request.ProjectMemberRequest;
import com.bridgelabz.labone.dto.request.ProjectMemberUpdateRequest;
import com.bridgelabz.labone.dto.request.ProjectUpdateRequest;
import com.bridgelabz.labone.dto.response.ProjectDetailResponse;
import com.bridgelabz.labone.dto.response.ProjectKpiResponse;
import com.bridgelabz.labone.dto.response.ProjectMemberResponse;
import com.bridgelabz.labone.dto.response.ProjectResponse;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.entity.AppUser;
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
import com.bridgelabz.labone.service.impl.ProjectServiceImpl;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    private static final String PROJECT_ID = "project-1";
    private static final String LAB = "lab-srm";
    private static final String OTHER_LAB = "lab-cht";
    private static final String LEAD = "lead-1";
    private static final String MEMBER = "member-1";

    // 20:00 UTC on Sunday is 01:30 on Monday in IST
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-20T20:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate MONDAY_IST = LocalDate.of(2026, 12, 21);

    @Mock ProjectRepository projectRepository;
    @Mock ProjectMemberRepository projectMemberRepository;
    @Mock ProjectStatsRepository projectStatsRepository;
    @Mock AppUserRepository appUserRepository;
    @Mock CoeLabRepository coeLabRepository;
    @Mock ScopeService scopeService;
    @Mock AuditService auditService;

    private ProjectServiceImpl service;
    private Project project;

    @BeforeEach
    void setUp() {
        service = new ProjectServiceImpl(projectRepository, projectMemberRepository, projectStatsRepository,
                appUserRepository, coeLabRepository, scopeService, auditService, CLOCK);

        project = new Project();
        project.setId(PROJECT_ID);
        project.setName("SupportIQ");
        project.setCoeLabId(LAB);
        project.setLeadId(LEAD);
        project.setStartDate(LocalDate.of(2026, 12, 1));
        project.setEndDate(LocalDate.of(2027, 3, 31));

        lenient().when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        lenient().when(projectRepository.findByIdForUpdate(PROJECT_ID)).thenReturn(Optional.of(project));
        lenient().when(projectRepository.save(any())).thenAnswer(inv -> {
            Project saved = inv.getArgument(0);
            saved.setId(PROJECT_ID);
            return saved;
        });
        lenient().when(projectRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(projectMemberRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(coeLabRepository.existsById(anyString())).thenReturn(true);
        user(LEAD, "Lena Lead", "ENG_LEAD", "ACTIVE");
        user(MEMBER, "Mina Member", "SE", "ACTIVE");
    }

    @Test
    void findVisibleProject_isEmptyOutOfScope_andTellsWhetherTheCallerIsOnIt() {
        callerIs(scope("SE", "OWN", OTHER_LAB, Set.of(), Set.of("caller")));
        assertThat(service.findVisibleProject(PROJECT_ID)).isEmpty();

        callerIs(ceo());
        assertThat(service.findVisibleProject(PROJECT_ID).orElseThrow().leadOrMember()).isFalse();
        when(projectMemberRepository.existsById(new ProjectMemberId(PROJECT_ID, "caller"))).thenReturn(true);
        assertThat(service.findVisibleProject(PROJECT_ID).orElseThrow().leadOrMember()).isTrue();
    }

    // ---- assignees ----

    @Test
    void addAssignee_nonMember_joinsAtFourHours_withoutTheManageProjectsPermission() {
        callerIs(moduleLead());

        service.addAssignee(PROJECT_ID, MEMBER);

        ProjectMember added = savedMember();
        assertThat(added.getUserId()).isEqualTo(MEMBER);
        assertThat(added.getRole()).isEqualTo("Developer");
        assertThat(added.getPlannedHoursWeek()).isEqualTo((short) 4);
        assertThat(added.getAddedBy()).isEqualTo("caller");
        verify(auditService).log(eq(AuditConstants.CREATE), eq(AuditConstants.ENTITY_PROJECT_MEMBER),
                eq(PROJECT_ID + "/" + MEMBER), eq(MEMBER), anyString(), isNull(), any());
    }

    @Test
    void addAssignee_member_changesNothing() {
        callerIs(moduleLead());
        when(projectMemberRepository.existsById(new ProjectMemberId(PROJECT_ID, MEMBER))).thenReturn(true);

        service.addAssignee(PROJECT_ID, MEMBER);

        verify(projectMemberRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void addAssignee_inactiveOrCLevel_isRefused() {
        callerIs(ceo());
        user(MEMBER, "Mina Member", "SE", "INACTIVE");
        assertThatThrownBy(() -> service.addAssignee(PROJECT_ID, MEMBER))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("ACTIVE");
        user(MEMBER, "Mina Member", "COO", "ACTIVE");
        assertThatThrownBy(() -> service.addAssignee(PROJECT_ID, MEMBER))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("CoE Lab Head");
        verify(projectMemberRepository, never()).save(any());
    }

    // ---- create ----

    @Test
    void createProject_addsLeadAsMemberAndAudits() {
        callerIs(labHead());

        ProjectResponse response = service.createProject(request("  SupportIQ ", LAB, LEAD));

        assertThat(response.name()).isEqualTo("SupportIQ");
        assertThat(response.type()).isEqualTo("INTERNAL");
        assertThat(response.status()).isEqualTo("PLANNING");
        assertThat(response.createdBy()).isEqualTo("caller");
        ProjectMember lead = savedMember();
        assertThat(lead.getUserId()).isEqualTo(LEAD);
        assertThat(lead.getRole()).isEqualTo("Project lead");
        assertThat(lead.getPlannedHoursWeek()).isEqualTo((short) 8);
        assertThat(lead.getAddedBy()).isEqualTo("caller");
        verify(auditService).log(eq(AuditConstants.CREATE), eq(AuditConstants.ENTITY_PROJECT), eq(PROJECT_ID),
                isNull(), anyString(), isNull(), eq(response));
    }

    @Test
    void createProject_usesGivenLeadHours() {
        callerIs(ceo());
        ProjectUpdateRequest request = request("SupportIQ", LAB, LEAD);
        request.setLeadPlannedHoursWeek((short) 12);

        service.createProject(request);

        assertThat(savedMember().getPlannedHoursWeek()).isEqualTo((short) 12);
    }

    @Test
    void createProject_withoutManageProjects_isForbidden() {
        callerIs(scope("SE", "OWN", LAB, Set.of(), Set.of("caller")));

        assertThatThrownBy(() -> service.createProject(request("SupportIQ", LAB, LEAD)))
                .isInstanceOf(AccessDeniedException.class);
        verify(projectRepository, never()).save(any());
    }

    @Test
    void createProject_inAnotherCoeLab_isForbidden() {
        callerIs(labHead());

        assertThatThrownBy(() -> service.createProject(request("SupportIQ", OTHER_LAB, LEAD)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void createProject_byCto_inAnyCoeLab() {
        callerIs(scope("CTO", "BELOW_CTO", null, Set.of("MANAGE_PROJECTS"), Set.of("caller", LEAD)));

        assertThat(service.createProject(request("SupportIQ", OTHER_LAB, LEAD)).coeLabId()).isEqualTo(OTHER_LAB);
    }

    @Test
    void createProject_duplicateName_isConflict() {
        callerIs(ceo());
        when(projectRepository.existsByNameIgnoreCase("SupportIQ")).thenReturn(true);

        assertThatThrownBy(() -> service.createProject(request("SupportIQ", LAB, LEAD)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void createProject_endBeforeStart_isRejected() {
        callerIs(ceo());
        ProjectUpdateRequest request = request("SupportIQ", LAB, LEAD);
        request.setEndDate(request.getStartDate().minusDays(1));

        assertThatThrownBy(() -> service.createProject(request)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void createProject_unknownCoeLab_isNotFound() {
        callerIs(ceo());
        when(coeLabRepository.existsById("nope")).thenReturn(false);

        assertThatThrownBy(() -> service.createProject(request("SupportIQ", "nope", LEAD)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createProject_leadOutsideScope_isNotFound() {
        callerIs(labHead());
        doThrow(new ResourceNotFoundException("User", "stranger"))
                .when(scopeService).assertCanAccessUser(any(), eq("stranger"));

        assertThatThrownBy(() -> service.createProject(request("SupportIQ", LAB, "stranger")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createProject_inactiveLead_isRejected() {
        callerIs(ceo());
        user(LEAD, "Lena Lead", "ENG_LEAD", "INACTIVE");

        assertThatThrownBy(() -> service.createProject(request("SupportIQ", LAB, LEAD)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CEO", "COO", "CTO"})
    void createProject_leadAboveCoeHead_isRejected(String designation) {
        callerIs(ceo());
        user(LEAD, "Lena Lead", designation, "ACTIVE");

        assertThatThrownBy(() -> service.createProject(request("SupportIQ", LAB, LEAD)))
                .isInstanceOf(BusinessRuleException.class);
    }

    // ---- read ----

    @Test
    void getAllProjects_passesScopeAndCleanFilters() {
        callerIs(labHead());
        when(projectRepository.findWithFilters(any(), any(), any(), anyBoolean(), any(), any(), any()))
                .thenAnswer(inv -> new PageImpl<>(List.of(project), inv.getArgument(6), 1));

        var page = service.getAllProjects("  iq ", " ", "ACTIVE", PageRequest.of(0, 25));

        assertThat(page.getContent()).extracting(ProjectResponse::id).containsExactly(PROJECT_ID);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(projectRepository).findWithFilters(eq("iq"), isNull(), eq("ACTIVE"), eq(false), eq(LAB),
                eq(Set.of("caller", LEAD, MEMBER)), pageable.capture());
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by("name"));
    }

    @Test
    void getAllProjects_unknownSortField_isRejectedBeforeTheQuery() {
        callerIs(ceo());

        assertThatThrownBy(() -> service.getAllProjects(null, null, null, PageRequest.of(0, 25, Sort.by("nope"))))
                .isInstanceOf(PropertyReferenceException.class);
        verifyNoInteractions(projectRepository);
    }

    @Test
    void getProjectById_outOfScope_isNotFound() {
        callerIs(scope("SE", "OWN", LAB, Set.of(), Set.of("caller")));

        assertThatThrownBy(() -> service.getProjectById(PROJECT_ID)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getProjectById_takesTodayAndWeekFromIst() {
        callerIs(ceo());
        members(member(LEAD, "Project lead", 8), member(MEMBER, "Developer", 20));
        ProjectKpiResponse kpis = new ProjectKpiResponse(4, 1, 25, 2, 1, 1, 0, 1, 0, 6.5, 20);
        when(projectStatsRepository.findKpis(PROJECT_ID, MONDAY_IST)).thenReturn(kpis);
        when(projectStatsRepository.findLoggedMinutesByUser(PROJECT_ID, MONDAY_IST, MONDAY_IST.plusDays(5)))
                .thenReturn(Map.of(MEMBER, 390));
        when(projectStatsRepository.findOpenTaskCountsByUser(PROJECT_ID)).thenReturn(Map.of(MEMBER, 3));

        ProjectDetailResponse response = service.getProjectById(PROJECT_ID);

        assertThat(response.kpis()).isEqualTo(kpis);
        assertThat(response.weekStart()).isEqualTo(MONDAY_IST);
        assertThat(response.plannedHoursWeek()).isEqualTo(28);
        assertThat(response.team()).extracting("userId", "lead", "loggedHoursThisWeek", "openTasks")
                .containsExactly(
                        tuple(LEAD, true, 0.0, 0),
                        tuple(MEMBER, false, 6.5, 3));
    }

    // ---- update ----

    @Test
    void updateProject_newLeadJoinsAndTypeAndStatusAreKeptWhenOmitted() {
        callerIs(labHead());
        project.setType("CLIENT");
        project.setStatus("ACTIVE");

        ProjectResponse response = service.updateProject(PROJECT_ID, request("SupportIQ v2", LAB, MEMBER));

        assertThat(response.name()).isEqualTo("SupportIQ v2");
        assertThat(response.type()).isEqualTo("CLIENT");
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(savedMember().getUserId()).isEqualTo(MEMBER);
        ArgumentCaptor<Object> before = ArgumentCaptor.forClass(Object.class);
        verify(auditService).log(eq(AuditConstants.UPDATE), eq(AuditConstants.ENTITY_PROJECT), eq(PROJECT_ID),
                isNull(), anyString(), before.capture(), eq(response));
        assertThat(((ProjectResponse) before.getValue()).name()).isEqualTo("SupportIQ");
    }

    @Test
    void updateProject_newLeadWhoIsAMember_swapsRolesAndAuditsBoth() {
        callerIs(labHead());
        ProjectMember oldLead = member(LEAD, "Project lead", 8);
        ProjectMember newLead = member(MEMBER, "Developer", 20);
        members(oldLead, newLead);
        existingMember(oldLead);
        existingMember(newLead);

        service.updateProject(PROJECT_ID, request("SupportIQ", LAB, MEMBER));

        assertThat(oldLead.getRole()).isEqualTo("Developer");
        assertThat(newLead.getRole()).isEqualTo("Project lead");
        assertThat(newLead.getPlannedHoursWeek()).isEqualTo((short) 20);
        verify(projectMemberRepository, never()).save(any());
        for (String userId : List.of(LEAD, MEMBER)) {
            verify(auditService).log(eq(AuditConstants.UPDATE), eq(AuditConstants.ENTITY_PROJECT_MEMBER),
                    eq(PROJECT_ID + "/" + userId), eq(userId), anyString(), any(), any());
        }
    }

    @Test
    void updateProject_oldLeadWithAnotherRole_keepsIt() {
        callerIs(labHead());
        ProjectMember oldLead = member(LEAD, "Architect", 8);
        existingMember(oldLead);

        service.updateProject(PROJECT_ID, request("SupportIQ", LAB, MEMBER));

        assertThat(oldLead.getRole()).isEqualTo("Architect");
    }

    @Test
    void updateProject_staleVersion_isConflict() {
        callerIs(labHead());
        ProjectUpdateRequest request = request("SupportIQ v2", LAB, LEAD);
        request.setVersion(1);

        assertThatThrownBy(() -> service.updateProject(PROJECT_ID, request)).isInstanceOf(ConflictException.class);
        assertThat(project.getName()).isEqualTo("SupportIQ");
    }

    @Test
    void updateProject_unchangedLeadIsNotRechecked() {
        callerIs(labHead());
        user(LEAD, "Lena Lead", "ENG_LEAD", "INACTIVE");

        assertThat(service.updateProject(PROJECT_ID, request("Renamed", LAB, LEAD)).name()).isEqualTo("Renamed");
    }

    @Test
    void updateProject_movingToAnotherCoeLab_isForbidden() {
        callerIs(labHead());

        assertThatThrownBy(() -> service.updateProject(PROJECT_ID, request("SupportIQ", OTHER_LAB, LEAD)))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(project.getCoeLabId()).isEqualTo(LAB);
    }

    @Test
    void updateProject_visibleInAnotherCoeLab_isForbidden() {
        callerIs(labHead());
        project.setCoeLabId(OTHER_LAB); // seen through its lead

        assertThatThrownBy(() -> service.updateProject(PROJECT_ID, request("SupportIQ", OTHER_LAB, LEAD)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void updateProject_droppingTheLabWhenLeadIsOutOfScope_isForbidden() {
        callerIs(scope("COE_HEAD", "COE_LAB_AND_REPORTING_LINE", LAB, Set.of("MANAGE_PROJECTS"), Set.of("caller")));

        assertThatThrownBy(() -> service.updateProject(PROJECT_ID, request("SupportIQ", null, LEAD)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void updateProject_duplicateName_isConflict() {
        callerIs(ceo());
        when(projectRepository.existsByNameIgnoreCaseAndIdNot("Taken", PROJECT_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.updateProject(PROJECT_ID, request("Taken", LAB, LEAD)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void updateProject_missing_isNotFound() {
        callerIs(ceo());

        assertThatThrownBy(() -> service.updateProject("nope", request("SupportIQ", LAB, LEAD)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---- delete ----

    @Test
    void deleteProject_removesMembersAndAudits() {
        callerIs(labHead());

        service.deleteProject(PROJECT_ID);

        verify(projectMemberRepository).deleteByProjectId(PROJECT_ID);
        verify(projectRepository).delete(project);
        verify(auditService).log(eq(AuditConstants.DELETE), eq(AuditConstants.ENTITY_PROJECT), eq(PROJECT_ID),
                isNull(), anyString(), any(ProjectResponse.class), isNull());
    }

    @Test
    void deleteProject_withTasks_isConflict() {
        callerIs(ceo());
        when(projectStatsRepository.hasTasks(PROJECT_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.deleteProject(PROJECT_ID)).isInstanceOf(ConflictException.class);
        verify(projectRepository, never()).delete(any());
    }

    @Test
    void deleteProject_withLoggedHours_isConflict() {
        callerIs(ceo());
        when(projectStatsRepository.hasTimesheetEntries(PROJECT_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.deleteProject(PROJECT_ID)).isInstanceOf(ConflictException.class);
        verify(projectRepository, never()).delete(any());
    }

    // ---- members ----

    @Test
    void addMember_savesRoleAndHoursAndAudits() {
        callerIs(labHead());

        ProjectMemberResponse response = service.addMember(PROJECT_ID, memberRequest(MEMBER, " Developer ", 20));

        assertThat(response.role()).isEqualTo("Developer");
        assertThat(response.plannedHoursWeek()).isEqualTo(20);
        assertThat(response.lead()).isFalse();
        verify(auditService).log(eq(AuditConstants.CREATE), eq(AuditConstants.ENTITY_PROJECT_MEMBER),
                eq(PROJECT_ID + "/" + MEMBER), eq(MEMBER), anyString(), isNull(), eq(response));
    }

    @Test
    void addMember_twice_isConflict() {
        callerIs(labHead());
        when(projectMemberRepository.existsById(new ProjectMemberId(PROJECT_ID, MEMBER))).thenReturn(true);

        assertThatThrownBy(() -> service.addMember(PROJECT_ID, memberRequest(MEMBER, "Developer", 20)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void addMember_inactiveUser_isRejected() {
        callerIs(labHead());
        user(MEMBER, "Mina Member", "SE", "INACTIVE");

        assertThatThrownBy(() -> service.addMember(PROJECT_ID, memberRequest(MEMBER, "Developer", 20)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void addMember_byProjectLeadWithoutManageProjects_isForbidden() {
        callerIs(scope("MODULE_LEAD", "TEAM_AND_LED_PROJECTS", LAB, Set.of("ADD_TASKS"), Set.of("caller", LEAD)));

        assertThatThrownBy(() -> service.addMember(PROJECT_ID, memberRequest(MEMBER, "Developer", 20)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void updateMember_changesRoleAndHoursAndAuditsBothStates() {
        callerIs(labHead());
        existingMember(member(MEMBER, "Developer", 8));

        ProjectMemberResponse response = service.updateMember(PROJECT_ID, MEMBER, updateRequest("Tester", 24));

        assertThat(response.role()).isEqualTo("Tester");
        assertThat(response.plannedHoursWeek()).isEqualTo(24);
        ArgumentCaptor<Object> before = ArgumentCaptor.forClass(Object.class);
        verify(auditService).log(eq(AuditConstants.UPDATE), eq(AuditConstants.ENTITY_PROJECT_MEMBER), anyString(),
                eq(MEMBER), anyString(), before.capture(), eq(response));
        assertThat(((ProjectMemberResponse) before.getValue()).plannedHoursWeek()).isEqualTo(8);
    }

    @Test
    void updateMember_notAMember_isNotFound() {
        callerIs(labHead());

        assertThatThrownBy(() -> service.updateMember(PROJECT_ID, MEMBER, updateRequest("Tester", 24)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void removeMember_deletesAndAudits() {
        callerIs(labHead());
        ProjectMember member = member(MEMBER, "Developer", 8);
        existingMember(member);

        service.removeMember(PROJECT_ID, MEMBER);

        verify(projectMemberRepository).delete(member);
        verify(auditService).log(eq(AuditConstants.DELETE), eq(AuditConstants.ENTITY_PROJECT_MEMBER), anyString(),
                eq(MEMBER), anyString(), any(ProjectMemberResponse.class), isNull());
    }

    @Test
    void removeMember_lead_isRejected() {
        callerIs(labHead());
        existingMember(member(LEAD, "Project lead", 8));

        assertThatThrownBy(() -> service.removeMember(PROJECT_ID, LEAD)).isInstanceOf(BusinessRuleException.class);
        verify(projectMemberRepository, never()).delete(any());
    }

    @Test
    void removeMember_withOpenTasks_isConflict() {
        callerIs(labHead());
        existingMember(member(MEMBER, "Developer", 8));
        when(projectStatsRepository.countOpenTasks(PROJECT_ID, MEMBER)).thenReturn(2);

        assertThatThrownBy(() -> service.removeMember(PROJECT_ID, MEMBER)).isInstanceOf(ConflictException.class);
        verify(projectMemberRepository, never()).delete(any());
    }

    // ---- fixtures ----

    private void callerIs(ScopeContext scope) {
        when(scopeService.currentScope()).thenReturn(scope);
        lenient().when(scopeService.hasPermission(eq(scope), anyString()))
                .thenAnswer(inv -> scope.permissions().contains(inv.<String>getArgument(1)));
        lenient().when(scopeService.canAccessUser(eq(scope), anyString()))
                .thenAnswer(inv -> scope.orgWide() || scope.visibleUserIds().contains(inv.<String>getArgument(1)));
        lenient().doAnswer(inv -> {
            if (!inv.<Boolean>getArgument(0)) {
                throw new ResourceNotFoundException(inv.getArgument(1), inv.getArgument(2));
            }
            return null;
        }).when(scopeService).assertInScope(anyBoolean(), anyString(), anyString());
    }

    private static ScopeContext ceo() {
        return scope("CEO", "ORG", null, Set.of("MANAGE_PROJECTS"), Set.of());
    }

    private static ScopeContext moduleLead() {
        return scope("MODULE_LEAD", "TEAM_AND_LED_PROJECTS", LAB, Set.of("ASSIGN_TASKS"), Set.of("caller", MEMBER));
    }

    private static ScopeContext labHead() {
        return scope("COE_HEAD", "COE_LAB_AND_REPORTING_LINE", LAB, Set.of("MANAGE_PROJECTS"),
                Set.of("caller", LEAD, MEMBER));
    }

    private static ScopeContext scope(String designation, String level, String labId,
            Set<String> permissions, Set<String> visible) {
        return new ScopeContext("caller", designation, (short) 70, level, permissions, null, labId,
                "ORG".equals(level), visible, Set.of(), Set.of());
    }

    private void user(String id, String name, String designation, String status) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setFullName(name);
        user.setDesignationCode(designation);
        user.setStatus(status);
        lenient().when(appUserRepository.findById(id)).thenReturn(Optional.of(user));
    }

    private void members(ProjectMember... members) {
        when(projectMemberRepository.findByProjectIdIn(any())).thenReturn(List.of(members));
        when(appUserRepository.findAllById(any())).thenAnswer(inv -> {
            Iterable<String> ids = inv.getArgument(0);
            return StreamSupport.stream(ids.spliterator(), false)
                    .map(id -> appUserRepository.findById(id).orElseThrow()).toList();
        });
    }

    private void existingMember(ProjectMember member) {
        when(projectMemberRepository.findById(new ProjectMemberId(PROJECT_ID, member.getUserId())))
                .thenReturn(Optional.of(member));
    }

    private ProjectMember savedMember() {
        ArgumentCaptor<ProjectMember> saved = ArgumentCaptor.forClass(ProjectMember.class);
        verify(projectMemberRepository).save(saved.capture());
        return saved.getValue();
    }

    private static ProjectMember member(String userId, String role, int hours) {
        return new ProjectMember(PROJECT_ID, userId, role, (short) hours, "caller");
    }

    // Also valid for create, which ignores the version
    private static ProjectUpdateRequest request(String name, String coeLabId, String leadId) {
        ProjectUpdateRequest request = new ProjectUpdateRequest();
        request.setVersion(0);
        request.setName(name);
        request.setCoeLabId(coeLabId);
        request.setLeadId(leadId);
        request.setStartDate(LocalDate.of(2026, 12, 1));
        request.setEndDate(LocalDate.of(2027, 3, 31));
        return request;
    }

    private static ProjectMemberRequest memberRequest(String userId, String role, int hours) {
        ProjectMemberRequest request = new ProjectMemberRequest();
        request.setUserId(userId);
        request.setRole(role);
        request.setPlannedHoursWeek((short) hours);
        return request;
    }

    private static ProjectMemberUpdateRequest updateRequest(String role, int hours) {
        ProjectMemberUpdateRequest request = new ProjectMemberUpdateRequest();
        request.setRole(role);
        request.setPlannedHoursWeek((short) hours);
        return request;
    }
}
