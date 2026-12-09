package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.request.UserSkillRequest;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.Skill;
import com.bridgelabz.labone.entity.UserSkill;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppUserServiceTest {

    @Mock AppUserRepository appUserRepository;
    @Mock SkillRepository skillRepository;
    @Mock UserSkillRepository userSkillRepository;
    @Mock DesignationService designationService;
    @Mock CoeLabService coeLabService;
    @Mock AuditService auditService;

    @InjectMocks AppUserServiceImpl service;

    private AppUser manager;
    private AppUser user;

    @BeforeEach
    void setUp() {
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
        when(designationService.getRanksByCode(any())).thenReturn(Map.of("CEO", (short) 100));

        AppUserRequest req = buildRequest("CEO", "ceo2-id");
        assertThatThrownBy(() -> service.createAppUser(req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("higher rank");
    }

    // --- checkNoReportingLoop ---

    @Test
    void updateUser_reportingLoop_throwsBusinessRule() {
        AppUser userA = new AppUser();
        userA.setId("a");
        userA.setStatus("ACTIVE");
        userA.setDesignationCode("SE");
        userA.setManagerId(null);

        AppUser userB = new AppUser();
        userB.setId("b");
        userB.setStatus("ACTIVE");
        userB.setDesignationCode("CEO");
        userB.setManagerId("a"); // B already reports to A

        when(appUserRepository.findById("a")).thenReturn(Optional.of(userA));
        when(appUserRepository.existsByEmailAndIdNot(any(), eq("a"))).thenReturn(false);
        when(appUserRepository.findById("b")).thenReturn(Optional.of(userB));
        when(designationService.getRanksByCode(any())).thenReturn(Map.of("SE", (short) 20, "CEO", (short) 100));

        AppUserRequest req = buildRequest("SE", "b");
        req.setEmail("a@test.com");
        assertThatThrownBy(() -> service.updateAppUser("a", req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("loop");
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
        when(appUserRepository.findByManagerId("ceo-id")).thenReturn(List.of(unknownReport));
        when(designationService.getRanksByCode(any())).thenReturn(Map.of("JSE", (short) 10));
        when(appUserRepository.save(any())).thenReturn(ceoUser);
        when(userSkillRepository.findByUserId("ceo-id")).thenReturn(List.of());

        AppUserRequest req = buildRequest("JSE", null);
        req.setEmail("ceo@test.com");
        service.updateAppUser("ceo-id", req);

        verify(appUserRepository).save(any());
    }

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
        when(userSkillRepository.findByUserId("user-id")).thenReturn(List.of());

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
        when(userSkillRepository.saveAll(any())).thenReturn(List.of());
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

    // --- helpers ---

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
