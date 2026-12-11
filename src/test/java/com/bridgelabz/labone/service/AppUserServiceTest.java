package com.bridgelabz.labone.service;

import static org.mockito.ArgumentMatchers.eq;
import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.request.UserSkillRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.dto.response.ScopeContext;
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
import com.bridgelabz.labone.service.impl.AppUserServiceImpl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class AppUserServiceTest {

    @Mock AppUserRepository appUserRepository;
    @Mock DesignationRepository designationRepository;
    @Mock SkillRepository skillRepository;
    @Mock UserSkillRepository userSkillRepository;
    @Mock CoeLabRepository coeLabRepository;
    @Mock CoeLabService coeLabService;
    @Mock DesignationService designationService;
    @Mock AuditService auditService;
    @Mock Clock clock;
    @Mock ScopeService scopeService;

    @InjectMocks AppUserServiceImpl service;

    private AppUser manager;
    private AppUser user;
    private Designation ceoDesig;
    private Designation seDesig;
    private ScopeContext ceoScope;

    @BeforeEach
    void setUp() {
        ceoDesig = new Designation();
        ceoDesig.setCode("CEO");
        ceoDesig.setRank((short) 100);

        seDesig = new Designation();
        seDesig.setCode("SE");
        seDesig.setRank((short) 20);

        manager = new AppUser();
        manager.setId("manager-id");
        manager.setStatus("ACTIVE");
        manager.setDesignationCode("CEO");
        manager.setManagerId(null);

        user = new AppUser();
        user.setId("user-id");
        user.setStatus("ACTIVE");
        user.setDesignationCode("SE");
        user.setManagerId("manager-id");

        ceoScope = new ScopeContext("ceo-id", "CEO", (short) 100, "ORG", Set.of("MANAGE_PEOPLE"),
                null, null, true, Set.of(), Set.of(), Set.of());

        lenient().when(designationService.getDesignationByCode("SE"))
                .thenReturn(new DesignationResponse("SE", "Software Engineer", (short) 20, "my-day", true, "OWN", List.of()));
        lenient().when(designationService.getDesignationByCode("CEO"))
                .thenReturn(new DesignationResponse("CEO", "Chief Executive Officer", (short) 100, "reports", false, "ORG", List.of()));
        lenient().when(designationService.getRanksByCode(any()))
                .thenReturn(Map.of("CEO", (short) 100, "SE", (short) 20));
        lenient().when(scopeService.currentScope()).thenReturn(ceoScope);
        lenient().when(scopeService.hasPermission(any(ScopeContext.class), anyString())).thenAnswer(inv -> {
            ScopeContext s = inv.getArgument(0);
            String perm = inv.getArgument(1);
            return s != null && s.permissions().contains(perm);
        });
        lenient().when(scopeService.canActOnRank(any(ScopeContext.class), anyString())).thenReturn(true);
        lenient().when(scopeService.canAccessUser(any(ScopeContext.class), anyString())).thenAnswer(inv -> {
            ScopeContext s = inv.getArgument(0);
            String targetId = inv.getArgument(1);
            return s != null && (s.orgWide() || s.visibleUserIds().contains(targetId));
        });
        lenient().doAnswer(inv -> {
            ScopeContext s = inv.getArgument(0);
            String targetId = inv.getArgument(1);
            if (s == null || (!s.orgWide() && !s.visibleUserIds().contains(targetId))) {
                throw new ResourceNotFoundException("User", targetId);
            }
            return null;
        }).when(scopeService).assertCanAccessUser(any(ScopeContext.class), anyString());
    }

    // --- validateManager ---

    @Test
    void createUser_managerNotFound_throws404() {
        when(appUserRepository.existsByEmail(any())).thenReturn(false);
        when(appUserRepository.findById("bad-id")).thenReturn(Optional.empty());

        AppUserRequest req = buildRequest("SE", "bad-id");
        assertThatThrownBy(() -> service.createAppUser(req))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createUser_managerInactive_throwsBusinessRule() {
        manager.setStatus("INACTIVE");
        when(appUserRepository.existsByEmail(any())).thenReturn(false);
        when(appUserRepository.findById("manager-id")).thenReturn(Optional.of(manager));

        AppUserRequest req = buildRequest("SE", "manager-id");
        assertThatThrownBy(() -> service.createAppUser(req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("ACTIVE");
    }

    @Test
    void createUser_managerSameRank_throwsBusinessRule() {
        AppUser ceoManager = new AppUser();
        ceoManager.setId("ceo2-id");
        ceoManager.setStatus("ACTIVE");
        ceoManager.setDesignationCode("CEO");

        when(appUserRepository.existsByEmail(any())).thenReturn(false);
        when(appUserRepository.findById("ceo2-id")).thenReturn(Optional.of(ceoManager));

        AppUserRequest req = buildRequest("CEO", "ceo2-id");
        assertThatThrownBy(() -> service.createAppUser(req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("higher rank");
    }

    // --- checkNoReportingLoop ---

    @Test
    void updateUser_reportingLoop_throwsBusinessRule() {
        // A → B → A would be a loop; user A tries to set manager = B, but B already reports to A
        AppUser userA = new AppUser();
        userA.setId("a");
        userA.setStatus("ACTIVE");
        userA.setDesignationCode("SE");
        userA.setManagerId(null);

        AppUser userB = new AppUser();
        userB.setId("b");
        userB.setStatus("ACTIVE");
        userB.setDesignationCode("CEO"); // higher rank
        userB.setManagerId("a"); // B reports to A

        when(appUserRepository.findById("a")).thenReturn(Optional.of(userA));
        when(appUserRepository.existsByEmailAndIdNot(any(), eq("a"))).thenReturn(false);
        when(appUserRepository.findById("b")).thenReturn(Optional.of(userB));

        AppUserRequest req = buildRequest("SE", "b"); // A tries to report to B → loop
        req.setEmail("a@test.com");
        assertThatThrownBy(() -> service.updateAppUser("a", req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("loop");
    }

    // --- demotion guard ---
    @Test
    void updateUser_unknownNewDesignation_throwsBusinessRule() {
        AppUser ceoUser = new AppUser();
        ceoUser.setId("ceo-id");
        ceoUser.setStatus("ACTIVE");
        ceoUser.setDesignationCode("CEO");
        ceoUser.setEmail("ceo@test.com");

        when(appUserRepository.findById("ceo-id")).thenReturn(Optional.of(ceoUser));
        when(appUserRepository.existsByEmailAndIdNot(any(), eq("ceo-id"))).thenReturn(false);
        when(appUserRepository.findByManagerId("ceo-id")).thenReturn(List.of());
        when(designationService.getRanksByCode(any())).thenReturn(Map.of());

        AppUserRequest req = buildRequest("NO_SUCH_CODE", null);
        req.setEmail("ceo@test.com");
        assertThatThrownBy(() -> service.updateAppUser("ceo-id", req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Unknown designation");
        verify(appUserRepository, never()).save(any());
    }

    // --- updateStatus ---

    @Test
    void deactivate_withActiveDirectReports_throwsConflict() {
        when(appUserRepository.findById("manager-id")).thenReturn(Optional.of(manager));
        when(appUserRepository.existsByManagerIdAndStatus("manager-id", "ACTIVE")).thenReturn(true);

        assertThatThrownBy(() -> service.updateStatus("manager-id", "INACTIVE"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("active direct reports");
    }

    @Test
    void deactivate_noActiveDirectReports_succeeds() {
        when(appUserRepository.findById("manager-id")).thenReturn(Optional.of(manager));
        when(appUserRepository.existsByManagerIdAndStatus("manager-id", "ACTIVE")).thenReturn(false);
        when(appUserRepository.save(any())).thenReturn(manager);
        when(userSkillRepository.findByUserId("manager-id")).thenReturn(List.of());

        service.updateStatus("manager-id", "INACTIVE");

        verify(appUserRepository).save(manager);
    }

    // --- deleteAppUser ---

    @Test
    void delete_withDirectReports_throwsConflict() {
        when(appUserRepository.findById("manager-id")).thenReturn(Optional.of(manager));
        when(appUserRepository.findByManagerId("manager-id")).thenReturn(List.of(user));

        assertThatThrownBy(() -> service.deleteAppUser("manager-id"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("direct reports");
    }

    @Test
    void delete_isCoeLabHead_throwsConflict() {
        when(appUserRepository.findById("user-id")).thenReturn(Optional.of(user));
        when(appUserRepository.findByManagerId("user-id")).thenReturn(List.of());
        when(coeLabService.isHeadOfAnyLab("user-id")).thenReturn(true);

        assertThatThrownBy(() -> service.deleteAppUser("user-id"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("CoeLab head");
    }

    @Test
    void delete_hasVerifiedSkills_throwsConflict() {
        when(appUserRepository.findById("user-id")).thenReturn(Optional.of(user));
        when(appUserRepository.findByManagerId("user-id")).thenReturn(List.of());
        when(coeLabService.isHeadOfAnyLab("user-id")).thenReturn(false);
        when(userSkillRepository.existsByVerifiedBy("user-id")).thenReturn(true);

        assertThatThrownBy(() -> service.deleteAppUser("user-id"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("verified skills");
    }

    @Test
    void delete_clean_succeeds() {
        when(appUserRepository.findById("user-id")).thenReturn(Optional.of(user));
        when(appUserRepository.findByManagerId("user-id")).thenReturn(List.of());
        when(coeLabService.isHeadOfAnyLab("user-id")).thenReturn(false);
        when(userSkillRepository.existsByVerifiedBy("user-id")).thenReturn(false);

        service.deleteAppUser("user-id");

        verify(appUserRepository).delete(user);
    }

    // --- updateSkills ---

    @Test
    void updateSkills_duplicateSkillName_throwsBusinessRule() {
        when(appUserRepository.findById("user-id")).thenReturn(Optional.of(user));

        List<UserSkillRequest> skills = List.of(
                skillRequest("Java", (short) 3),
                skillRequest("java", (short) 4)
        );

        assertThatThrownBy(() -> service.updateSkills("user-id", skills))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Duplicate skill");
    }

    @Test
    void updateSkills_changeLevel_succeeds() {
        Skill java = new Skill("Java");
        java.setId((short) 1);

        UserSkill existingSkill = new UserSkill("user-id", (short) 1, (short) 3);
        when(appUserRepository.findById("user-id")).thenReturn(Optional.of(user));
        when(userSkillRepository.findByUserId("user-id")).thenReturn(List.of(existingSkill));
        when(skillRepository.findByNameIgnoreCase("Java")).thenReturn(Optional.of(java));
        when(skillRepository.findAllById(any())).thenReturn(List.of(java));

        service.updateSkills("user-id", List.of(skillRequest("Java", (short) 4)));

        verify(userSkillRepository).saveAll(any());
        verify(userSkillRepository, never()).deleteAll(any(List.class));
    }

    @Test
    void updateSkills_newSkillName_insertsWithAppAssignedId() {
        when(appUserRepository.findById("user-id")).thenReturn(Optional.of(user));
        when(userSkillRepository.findByUserId("user-id")).thenReturn(List.of());
        when(skillRepository.findByNameIgnoreCase("Kotlin")).thenReturn(Optional.empty());
        when(skillRepository.nextId()).thenReturn(4);

        service.updateSkills("user-id", List.of(skillRequest("Kotlin", (short) 2)));

        verify(skillRepository).insert((short) 4, "Kotlin");
        verify(skillRepository, never()).save(any());
    }

    // --- getAllAppUsers ---

    @Test
    void list_unknownSortField_rejectedBeforeQuerying() {
        assertThatThrownBy(() -> service.getAllAppUsers(null, null, null, null, null, null,
                PageRequest.of(0, 25, Sort.by("nope"))))
                .isInstanceOf(PropertyReferenceException.class);

        verifyNoInteractions(appUserRepository);
    }

    // --- scope enforcement ---

    @Test
    void getAllAppUsers_scopedCaller_passesVisibleUserIds() {
        ScopeContext scope = new ScopeContext(
                "eng-lead-1", "ENG_LEAD", (short) 60, "REPORTING_LINE",
                Set.of("MANAGE_PEOPLE"), null, null, false,
                Set.of("eng-lead-1", "user-id"), Set.of("user-id"), Set.of());
        when(scopeService.currentScope()).thenReturn(scope);
        when(appUserRepository.findWithFilters(
                isNull(), isNull(), isNull(), isNull(), isNull(),
                eq(true), eq(Set.of("eng-lead-1", "user-id")), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(user)));
        when(userSkillRepository.findByUserIdIn(List.of("user-id"))).thenReturn(List.of());

        var page = service.getAllAppUsers(null, null, null, null, null, null, PageRequest.of(0, 25));

        assertThat(page.getContent()).hasSize(1);
        verify(appUserRepository).findWithFilters(
                isNull(), isNull(), isNull(), isNull(), isNull(),
                eq(true), eq(Set.of("eng-lead-1", "user-id")), any(Pageable.class));
    }

    @Test
    void getAllAppUsers_emptyVisibleUserIds_returnsEmptyPageWithoutQuery() {
        ScopeContext scope = new ScopeContext(
                "se-1", "SE", (short) 20, "OWN",
                Set.of(), null, null, false,
                Set.of(), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(scope);

        var page = service.getAllAppUsers(null, null, null, null, null, null, PageRequest.of(0, 25));

        assertThat(page.getContent()).isEmpty();
        verifyNoInteractions(appUserRepository);
    }

    @Test
    void getAppUserById_outOfScope_throws404() {
        ScopeContext scope = new ScopeContext(
                "se-1", "SE", (short) 20, "OWN",
                Set.of(), null, null, false,
                Set.of("se-1"), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(scope);
        doThrow(new ResourceNotFoundException("User", "other-id"))
                .when(scopeService).assertCanAccessUser(scope, "other-id");

        assertThatThrownBy(() -> service.getAppUserById("other-id"))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(appUserRepository);
    }

    @Test
    void createAppUser_missingManagePeople_throwsAccessDenied() {
        ScopeContext scope = new ScopeContext(
                "se-1", "SE", (short) 20, "OWN",
                Set.of(), null, null, false,
                Set.of("se-1"), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(scope);
        when(scopeService.hasPermission(scope, "MANAGE_PEOPLE")).thenReturn(false);

        AppUserRequest req = buildRequest("SE", null);
        assertThatThrownBy(() -> service.createAppUser(req))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(appUserRepository);
    }

    @Test
    void createAppUser_cooCanCreateUserAcrossCoELabs() {
        ScopeContext cooScope = new ScopeContext(
                "coo-id", "COO", (short) 80, "ORG_BY_LOCATION",
                Set.of("MANAGE_PEOPLE"), "loc-1", null, true,
                Set.of(), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(cooScope);
        when(appUserRepository.existsByEmail(any())).thenReturn(false);
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(invocation -> {
            AppUser created = invocation.getArgument(0);
            created.setId("created-user-id");
            return created;
        });
        when(userSkillRepository.findByUserId("created-user-id")).thenReturn(List.of());

        AppUserRequest req = buildRequest("SE", null);
        req.setCoeLabId("lab-python");

        AppUserResponse created = service.createAppUser(req);

        assertThat(created.getId()).isEqualTo("created-user-id");
        verify(appUserRepository).save(any(AppUser.class));
    }

    @Test
    void createAppUser_equalOrHigherRank_throwsBusinessRule() {
        ScopeContext scope = new ScopeContext(
                "eng-lead-1", "ENG_LEAD", (short) 60, "REPORTING_LINE",
                Set.of("MANAGE_PEOPLE"), null, null, false,
                Set.of("eng-lead-1"), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(scope);
        when(scopeService.hasPermission(scope, "MANAGE_PEOPLE")).thenReturn(true);
        when(scopeService.canActOnRank(scope, "CTO")).thenReturn(false);

        AppUserRequest req = buildRequest("CTO", null);
        assertThatThrownBy(() -> service.createAppUser(req))
                .isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(appUserRepository);
    }

    @Test
    void anyOperation_noScope_throwsBadCredentials401() {
        when(scopeService.currentScope())
                .thenThrow(new BadCredentialsException("You don't have access to LabOne"));

        assertThatThrownBy(() -> service.getAppUserById("user-id"))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("You don't have access to LabOne");
    }

    @Test
    void createAppUser_coeHeadCreatingInOtherCoeLab_throwsAccessDenied() {
        ScopeContext coeHeadScope = new ScopeContext(
                "coe-1", "COE_HEAD", (short) 70, "COE_LAB_AND_REPORTING_LINE",
                Set.of("MANAGE_PEOPLE"), "loc-1", "lab-java", false,
                Set.of("coe-1"), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(coeHeadScope);

        AppUserRequest req = buildRequest("SE", null);
        req.setCoeLabId("lab-python");

        assertThatThrownBy(() -> service.createAppUser(req))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void updateAppUser_coeHeadMovingUserToOtherCoeLab_throwsAccessDenied() {
        ScopeContext coeHeadScope = new ScopeContext(
                "coe-1", "COE_HEAD", (short) 70, "COE_LAB_AND_REPORTING_LINE",
                Set.of("MANAGE_PEOPLE"), "loc-1", "lab-java", false,
                Set.of("coe-1", "user-id"), Set.of(), Set.of());
        user.setCoeLabId("lab-java");
        when(scopeService.currentScope()).thenReturn(coeHeadScope);
        when(appUserRepository.findById("user-id")).thenReturn(Optional.of(user));

        AppUserRequest req = buildRequest("SE", null);
        req.setEmail("user@bridgelabz.com");
        req.setCoeLabId("lab-python");

        assertThatThrownBy(() -> service.updateAppUser("user-id", req))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void updateStatus_coeHeadDeactivatingDirectReportInOtherCoeLab_throwsAccessDenied() {
        ScopeContext coeHeadScope = new ScopeContext(
                "coe-1", "COE_HEAD", (short) 70, "COE_LAB_AND_REPORTING_LINE",
                Set.of("MANAGE_PEOPLE"), "loc-1", "lab-java", false,
                Set.of("coe-1", "report-other-lab"), Set.of("report-other-lab"), Set.of());
        AppUser crossLabReport = new AppUser();
        crossLabReport.setId("report-other-lab");
        crossLabReport.setStatus("ACTIVE");
        crossLabReport.setDesignationCode("SE");
        crossLabReport.setCoeLabId("lab-python");
        crossLabReport.setManagerId("coe-1");

        when(scopeService.currentScope()).thenReturn(coeHeadScope);
        when(appUserRepository.findById("report-other-lab")).thenReturn(Optional.of(crossLabReport));

        assertThatThrownBy(() -> service.updateStatus("report-other-lab", "INACTIVE"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void getAppUserById_ctoAccessingCeo_throwsResourceNotFound404() {
        ScopeContext ctoScope = new ScopeContext(
                "cto-1", "CTO", (short) 90, "BELOW_CTO",
                Set.of("MANAGE_PEOPLE"), "loc-1", null, false,
                Set.of("cto-1", "user-id"), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(ctoScope);

        assertThatThrownBy(() -> service.getAppUserById("ceo-id"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateSkills_moduleLeadEditingOtherUserSkills_throwsAccessDenied() {
        ScopeContext modLeadScope = new ScopeContext(
                "mod-1", "MODULE_LEAD", (short) 50, "TEAM_AND_LED_PROJECTS",
                Set.of("ADD_TASKS", "ASSIGN_TASKS", "LOG_TIMESHEET", "APPROVE_TIMESHEETS"),
                "loc-1", "lab-1", false,
                Set.of("mod-1", "user-id"), Set.of("user-id"), Set.of("proj-1"));
        when(scopeService.currentScope()).thenReturn(modLeadScope);

        assertThatThrownBy(() -> service.updateSkills("user-id", List.of(skillRequest("Java", (short) 4))))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void updateSkills_moduleLeadEditingOwnSkills_succeeds() {
        ScopeContext modLeadScope = new ScopeContext(
                "mod-1", "MODULE_LEAD", (short) 50, "TEAM_AND_LED_PROJECTS",
                Set.of("ADD_TASKS", "ASSIGN_TASKS", "LOG_TIMESHEET", "APPROVE_TIMESHEETS"),
                "loc-1", "lab-1", false,
                Set.of("mod-1", "user-id"), Set.of("user-id"), Set.of("proj-1"));
        AppUser modLead = new AppUser();
        modLead.setId("mod-1");
        modLead.setStatus("ACTIVE");
        modLead.setDesignationCode("MODULE_LEAD");
        modLead.setCoeLabId("lab-1");

        Skill java = new Skill("Java");
        java.setId((short) 1);

        when(scopeService.currentScope()).thenReturn(modLeadScope);
        when(appUserRepository.findById("mod-1")).thenReturn(Optional.of(modLead));
        when(userSkillRepository.findByUserId("mod-1")).thenReturn(List.of());
        when(skillRepository.findByNameIgnoreCase("Java")).thenReturn(Optional.of(java));

        var response = service.updateSkills("mod-1", List.of(skillRequest("Java", (short) 4)));

        assertThat(response.getId()).isEqualTo("mod-1");
        verify(userSkillRepository).saveAll(any());
    }

    @Test
    void getActiveUserProfile_usesDesignationScopeLevelWhenPresent() {
        when(appUserRepository.findById("user-id")).thenReturn(Optional.of(user));
        when(designationService.getDesignationByCode("SE"))
                .thenReturn(new DesignationResponse("SE", "Software Engineer", (short) 20, "my_day", true, "OWN", List.of()));

        MeResponse me = service.getActiveUserProfile("user-id");

        assertThat(me.scope().level()).isEqualTo("OWN");
    }

    @Test
    void createUser_validRequest_savesAndReturnsNormalizedEmail() {
        when(appUserRepository.existsByEmail("new.user@bridgelabz.com")).thenReturn(false);
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> {
            AppUser saved = inv.getArgument(0);
            saved.setId("new-id");
            return saved;
        });
        when(userSkillRepository.findByUserId("new-id")).thenReturn(List.of());

        AppUserRequest req = buildRequest("SE", null);
        req.setEmail("  New.User@BridgeLabz.com ");
        var response = service.createAppUser(req);

        assertThat(response.getId()).isEqualTo("new-id");
        assertThat(response.getEmail()).isEqualTo("new.user@bridgelabz.com");
    }

    @Test
    void createUser_duplicateEmail_throwsConflict() {
        when(appUserRepository.existsByEmail("test@bridgelabz.com")).thenReturn(true);

        AppUserRequest req = buildRequest("SE", null);
        assertThatThrownBy(() -> service.createAppUser(req))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Email already exists");

        verify(appUserRepository, never()).save(any());
    }

    @Test
    void getAppUserById_found_returnsResponse() {
        when(appUserRepository.findById("user-id")).thenReturn(Optional.of(user));
        when(userSkillRepository.findByUserId("user-id")).thenReturn(List.of());

        var response = service.getAppUserById("user-id");

        assertThat(response.getId()).isEqualTo("user-id");
    }

    @Test
    void getAppUserById_notFound_throws404() {
        when(appUserRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getAppUserById("missing"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateUser_validRequest_savesAndReturnsResponse() {
        when(appUserRepository.findById("user-id")).thenReturn(Optional.of(user));
        when(appUserRepository.existsByEmailAndIdNot("updated@bridgelabz.com", "user-id")).thenReturn(false);
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userSkillRepository.findByUserId("user-id")).thenReturn(List.of());

        AppUserRequest req = buildRequest("SE", null);
        req.setEmail("updated@bridgelabz.com");
        var response = service.updateAppUser("user-id", req);

        assertThat(response.getId()).isEqualTo("user-id");
        assertThat(response.getEmail()).isEqualTo("updated@bridgelabz.com");
    }

    @Test
    void updateUser_notFound_throws404() {
        when(appUserRepository.findById("missing")).thenReturn(Optional.empty());

        AppUserRequest req = buildRequest("SE", null);
        assertThatThrownBy(() -> service.updateAppUser("missing", req))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateUser_duplicateEmail_throwsConflict() {
        when(appUserRepository.findById("user-id")).thenReturn(Optional.of(user));
        when(appUserRepository.existsByEmailAndIdNot("dup@bridgelabz.com", "user-id")).thenReturn(true);

        AppUserRequest req = buildRequest("SE", null);
        req.setEmail("dup@bridgelabz.com");
        assertThatThrownBy(() -> service.updateAppUser("user-id", req))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Email already exists");
    }

    @Test
    void createUser_unknownDesignation_throwsBusinessRule() {
        when(designationService.getDesignationByCode("UNKNOWN"))
                .thenThrow(new ResourceNotFoundException("Designation", "UNKNOWN"));

        AppUserRequest req = buildRequest("UNKNOWN", null);
        assertThatThrownBy(() -> service.createAppUser(req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Designation not found");

        verify(appUserRepository, never()).save(any());
    }

    @Test
    void updateUser_unknownDesignation_throwsBusinessRule() {
        when(appUserRepository.findById("user-id")).thenReturn(Optional.of(user));
        when(designationService.getDesignationByCode("UNKNOWN"))
                .thenThrow(new ResourceNotFoundException("Designation", "UNKNOWN"));

        AppUserRequest req = buildRequest("UNKNOWN", null);
        assertThatThrownBy(() -> service.updateAppUser("user-id", req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Designation not found");

        verify(appUserRepository, never()).save(any());
    }

    @Test
    void createUser_ctoCannotCreateCoo_throwsBusinessRule() {
        ScopeContext ctoScope = new ScopeContext(
                "cto-id", "CTO", (short) 90, "BELOW_CTO",
                Set.of("MANAGE_PEOPLE"), null, null, false, Set.of("cto-id"), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(ctoScope);
        when(designationService.getDesignationByCode("COO"))
                .thenReturn(new DesignationResponse("COO", "Chief Operating Officer", (short) 80, "approvals", false, "ORG_BY_LOCATION", List.of()));
        when(scopeService.canActOnRank(ctoScope, "COO")).thenReturn(false);

        AppUserRequest req = buildRequest("COO", null);
        assertThatThrownBy(() -> service.createAppUser(req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("equal or higher rank");
    }

    @Test
    void createUser_engineerHasNoManagePeoplePermission_throwsAccessDenied() {
        ScopeContext seScope = new ScopeContext(
                "se-id", "SE", (short) 20, "OWN",
                Set.of("UPDATE_TASK_STATUS", "LOG_TIMESHEET", "VIEW_REPORTS"),
                null, null, false, Set.of("se-id"), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(seScope);

        AppUserRequest req = buildRequest("ASE", null);
        assertThatThrownBy(() -> service.createAppUser(req))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void createUser_trimsDesignationCode_savesTrimmedValue() {
        when(appUserRepository.existsByEmail(any())).thenReturn(false);
        when(appUserRepository.save(any())).thenAnswer(inv -> {
            AppUser u = inv.getArgument(0);
            u.setId("new-id");
            return u;
        });
        when(userSkillRepository.findByUserId("new-id")).thenReturn(List.of());

        AppUserRequest req = buildRequest("  SE  ", null);
        AppUserResponse response = service.createAppUser(req);

        assertThat(response.getDesignationCode()).isEqualTo("SE");
        verify(designationService).getDesignationByCode("SE");
        verify(scopeService).canActOnRank(ceoScope, "SE");
    }

    // --- demotion guard ---

    @Test
    void updateUser_demotion_activeReportWouldRankAbove_throwsBusinessRule() {
        AppUser ceoUser = new AppUser();
        ceoUser.setId("ceo-id");
        ceoUser.setStatus("ACTIVE");
        ceoUser.setDesignationCode("CEO"); // current
        ceoUser.setManagerId(null);
        ceoUser.setEmail("ceo@test.com");

        AppUser sseReport = new AppUser();
        sseReport.setId("sse-id");
        sseReport.setStatus("ACTIVE");
        sseReport.setDesignationCode("SSE"); // rank 40, would exceed new JSE rank 10

        when(appUserRepository.findById("ceo-id")).thenReturn(Optional.of(ceoUser));
        when(appUserRepository.existsByEmailAndIdNot(any(), eq("ceo-id"))).thenReturn(false);
        when(designationService.getDesignationByCode("JSE"))
                .thenReturn(new DesignationResponse("JSE", "Junior Software Engineer", (short) 10, "my-day", true, "OWN", List.of()));
        when(appUserRepository.findByManagerId("ceo-id")).thenReturn(List.of(sseReport));
        // new designation JSE rank 10, report SSE rank 40 → should block
        when(designationService.getRanksByCode(any())).thenReturn(Map.of("JSE", (short) 10, "SSE", (short) 40));

        AppUserRequest req = buildRequest("JSE", null); // demote to JSE
        req.setEmail("ceo@test.com");
        assertThatThrownBy(() -> service.updateAppUser("ceo-id", req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("direct report");
    }

    @Test
    void updateUser_demotion_inactiveReportOnly_succeeds() {
        AppUser ceoUser = new AppUser();
        ceoUser.setId("ceo-id");
        ceoUser.setStatus("ACTIVE");
        ceoUser.setDesignationCode("CEO");
        ceoUser.setManagerId(null);
        ceoUser.setEmail("ceo@test.com");

        AppUser inactiveReport = new AppUser();
        inactiveReport.setId("r-id");
        inactiveReport.setStatus("INACTIVE"); // INACTIVE → skipped by guard
        inactiveReport.setDesignationCode("SSE");

        when(appUserRepository.findById("ceo-id")).thenReturn(Optional.of(ceoUser));
        when(appUserRepository.existsByEmailAndIdNot(any(), eq("ceo-id"))).thenReturn(false);
        when(designationService.getDesignationByCode("JSE"))
                .thenReturn(new DesignationResponse("JSE", "Junior Software Engineer", (short) 10, "my-day", true, "OWN", List.of()));
        when(appUserRepository.findByManagerId("ceo-id")).thenReturn(List.of(inactiveReport));
        when(designationService.getRanksByCode(any())).thenReturn(Map.of("JSE", (short) 10));
        when(appUserRepository.save(any())).thenReturn(ceoUser);
        when(userSkillRepository.findByUserId("ceo-id")).thenReturn(List.of());

        AppUserRequest req = buildRequest("JSE", null);
        req.setEmail("ceo@test.com");
        service.updateAppUser("ceo-id", req); // should not throw

        verify(appUserRepository).save(any());
    }

    @Test
    void updateUser_demotion_reportWithUnknownDesignation_isSkipped() {
        AppUser ceoUser = new AppUser();
        ceoUser.setId("ceo-id");
        ceoUser.setStatus("ACTIVE");
        ceoUser.setDesignationCode("CEO");
        ceoUser.setEmail("ceo@test.com");

        AppUser unknownReport = new AppUser();
        unknownReport.setId("r-id");
        unknownReport.setStatus("ACTIVE");
        unknownReport.setDesignationCode("RETIRED_CODE");

        when(appUserRepository.findById("ceo-id")).thenReturn(Optional.of(ceoUser));
        when(appUserRepository.existsByEmailAndIdNot(any(), eq("ceo-id"))).thenReturn(false);
        when(designationService.getDesignationByCode("JSE"))
                .thenReturn(new DesignationResponse("JSE", "Junior Software Engineer", (short) 10, "my-day", true, "OWN", List.of()));
        when(appUserRepository.findByManagerId("ceo-id")).thenReturn(List.of(unknownReport));
        when(designationService.getRanksByCode(any())).thenReturn(Map.of("JSE", (short) 10));
        when(appUserRepository.save(any())).thenReturn(ceoUser);
        when(userSkillRepository.findByUserId("ceo-id")).thenReturn(List.of());

        AppUserRequest req = buildRequest("JSE", null);
        req.setEmail("ceo@test.com");
        service.updateAppUser("ceo-id", req);

        verify(appUserRepository).save(any());
    }

    // --- helpers ---

    @Test
    void devSignIn_activeUser_returnsProfileAndWritesAuditRow() {
        user.setEmail("se-1@example.test");
        when(appUserRepository.findByEmail("se-1@example.test")).thenReturn(Optional.of(user));
        when(designationService.getDesignationByCode("SE"))
                .thenReturn(new DesignationResponse("SE", "Software Engineer", (short) 20, "my_day", true, "OWN", List.of()));

        MeResponse me = service.devSignIn("  SE-1@Example.test ");

        assertThat(me.id()).isEqualTo("user-id");
        verify(auditService).logAsActor(eq("user-id"), eq("DEV_SIGN_IN"), eq("app_user"), eq("user-id"),
                eq("user-id"), anyString(), isNull(), isNull());
    }

    @Test
    void devSignIn_inactiveUser_isRejectedWithoutAuditRow() {
        user.setStatus("INACTIVE");
        when(appUserRepository.findByEmail("se-1@example.test")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.devSignIn("se-1@example.test"))
                .isInstanceOf(org.springframework.security.authentication.DisabledException.class);
        verifyNoInteractions(auditService);
    }

    @Test
    void devSignIn_unknownEmail_isRejected() {
        when(appUserRepository.findByEmail("nobody@example.test")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.devSignIn("nobody@example.test"))
                .isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(auditService);
    }

    private AppUserRequest buildRequest(String designationCode, String managerId) {
        AppUserRequest req = new AppUserRequest();
        req.setEmail("test@bridgelabz.com");
        req.setFullName("Test User");
        req.setDesignationCode(designationCode);
        req.setManagerId(managerId);
        return req;
    }

    private UserSkillRequest skillRequest(String name, short level) {
        UserSkillRequest req = new UserSkillRequest();
        req.setSkillName(name);
        req.setLevel(level);
        return req;
    }
}
