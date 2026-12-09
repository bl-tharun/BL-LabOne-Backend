package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.service.impl.ScopeServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.DisabledException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScopeServiceTest {

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private DesignationRepository designationRepository;

    @Mock
    private JdbcTemplate jdbcTemplate;

    private ScopeServiceImpl scopeService;

    @BeforeEach
    void setUp() {
        scopeService = new ScopeServiceImpl(appUserRepository, designationRepository, jdbcTemplate);
        lenient().when(appUserRepository.findByManagerId(anyString())).thenReturn(List.of());
        lenient().when(jdbcTemplate.queryForList(anyString(), eq(String.class), anyString())).thenReturn(List.of());
    }

    // --- All 7 scope_levels ---

    @Test
    void resolveForUser_orgScope_setsOrgWideAndAllowsAnyUser() {
        AppUser ceo = user("ceo-1", "CEO", "ACTIVE", "loc-1", null);
        Designation ceoDesig = designation("CEO", (short) 100, "ORG",
                List.of("MANAGE_LOCATIONS", "MANAGE_COE_LABS", "MANAGE_PEOPLE"));

        when(appUserRepository.findById("ceo-1")).thenReturn(Optional.of(ceo));
        when(designationRepository.findById("CEO")).thenReturn(Optional.of(ceoDesig));

        ScopeContext scope = scopeService.resolveForUser("ceo-1");

        assertThat(scope.orgWide()).isTrue();
        assertThat(scope.scopeLevel()).isEqualTo("ORG");
        assertThat(scope.visibleUserIds()).isEmpty();
        assertThat(scope.permissions()).containsExactlyInAnyOrder(
                "MANAGE_LOCATIONS", "MANAGE_COE_LABS", "MANAGE_PEOPLE");
        assertThat(scopeService.canAccessUser(scope, "anyone-else")).isTrue();
    }

    @Test
    void resolveForUser_orgByLocationScope_setsOrgWideWithLocationId() {
        AppUser coo = user("coo-1", "COO", "ACTIVE", "loc-blr", null);
        Designation cooDesig = designation("COO", (short) 90, "ORG_BY_LOCATION",
                List.of("MANAGE_LOCATIONS", "MANAGE_PEOPLE"));

        when(appUserRepository.findById("coo-1")).thenReturn(Optional.of(coo));
        when(designationRepository.findById("COO")).thenReturn(Optional.of(cooDesig));

        ScopeContext scope = scopeService.resolveForUser("coo-1");

        assertThat(scope.orgWide()).isTrue();
        assertThat(scope.scopeLevel()).isEqualTo("ORG_BY_LOCATION");
        assertThat(scope.locationId()).isEqualTo("loc-blr");
        assertThat(scope.visibleUserIds()).isEmpty();
        assertThat(scopeService.canAccessUser(scope, "remote-user")).isTrue();
    }

    @Test
    void resolveForUser_belowCtoScope_setsOrgWide() {
        AppUser cto = user("cto-1", "CTO", "ACTIVE", "loc-blr", null);
        Designation ctoDesig = designation("CTO", (short) 90, "BELOW_CTO",
                List.of("MANAGE_COE_LABS", "MANAGE_PEOPLE"));

        when(appUserRepository.findById("cto-1")).thenReturn(Optional.of(cto));
        when(designationRepository.findById("CTO")).thenReturn(Optional.of(ctoDesig));

        ScopeContext scope = scopeService.resolveForUser("cto-1");

        assertThat(scope.orgWide()).isTrue();
        assertThat(scope.scopeLevel()).isEqualTo("BELOW_CTO");
        assertThat(scope.visibleUserIds()).isEmpty();
        assertThat(scopeService.canAccessUser(scope, "eng-1")).isTrue();
    }

    @Test
    void resolveForUser_coeLabAndReportingLineScope_includesCallerReportingLineAndCoeMembers() {
        AppUser coeHead = user("coe-1", "COE_HEAD", "ACTIVE", "loc-1", "lab-java");
        AppUser directReport = user("eng-lead-1", "ENG_LEAD", "ACTIVE", "loc-1", "lab-other");
        AppUser coeMember = user("se-coe", "SE", "ACTIVE", "loc-2", "lab-java");
        Designation coeDesig = designation("COE_HEAD", (short) 70, "COE_LAB_AND_REPORTING_LINE",
                List.of("MANAGE_PEOPLE", "MANAGE_PROJECTS"));

        when(appUserRepository.findById("coe-1")).thenReturn(Optional.of(coeHead));
        when(designationRepository.findById("COE_HEAD")).thenReturn(Optional.of(coeDesig));
        when(appUserRepository.findByManagerId("coe-1")).thenReturn(List.of(directReport));
        when(appUserRepository.findWithFilters(null, null, "lab-java", null, null, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(coeHead, coeMember)));

        ScopeContext scope = scopeService.resolveForUser("coe-1");

        assertThat(scope.orgWide()).isFalse();
        assertThat(scope.coeLabId()).isEqualTo("lab-java");
        assertThat(scope.directReportIds()).containsExactly("eng-lead-1");
        assertThat(scope.visibleUserIds()).containsExactlyInAnyOrder("coe-1", "eng-lead-1", "se-coe");
        assertThat(scopeService.canAccessUser(scope, "se-coe")).isTrue();
        assertThat(scopeService.canAccessUser(scope, "outside-user")).isFalse();
    }

    @Test
    void resolveForUser_coeLabScopeWithNullCoeLabId_skipsCoeQuery() {
        AppUser aph = user("aph-1", "ASST_PRACTICE_HEAD", "ACTIVE", "loc-1", null);
        AppUser report = user("se-1", "SE", "ACTIVE", "loc-1", null);
        Designation aphDesig = designation("ASST_PRACTICE_HEAD", (short) 40, "COE_LAB_AND_REPORTING_LINE",
                List.of("MANAGE_PEOPLE"));

        when(appUserRepository.findById("aph-1")).thenReturn(Optional.of(aph));
        when(designationRepository.findById("ASST_PRACTICE_HEAD")).thenReturn(Optional.of(aphDesig));
        when(appUserRepository.findByManagerId("aph-1")).thenReturn(List.of(report));

        ScopeContext scope = scopeService.resolveForUser("aph-1");

        assertThat(scope.visibleUserIds()).containsExactlyInAnyOrder("aph-1", "se-1");
        verify(appUserRepository, never()).findWithFilters(any(), any(), any(), any(), any(), any());
    }

    @Test
    void resolveForUser_reportingLineScope_multiHopWithCycleGuard() {
        AppUser engLead = user("lead-1", "ENG_LEAD", "ACTIVE", "loc-1", "lab-1");
        AppUser modLead = user("mod-1", "MODULE_LEAD", "ACTIVE", "loc-1", "lab-1");
        AppUser sse = user("sse-1", "SSE", "ACTIVE", "loc-1", "lab-1");
        AppUser ase = user("ase-1", "ASE", "ACTIVE", "loc-1", "lab-1");
        Designation leadDesig = designation("ENG_LEAD", (short) 60, "REPORTING_LINE",
                List.of("MANAGE_PROJECTS", "APPROVE_TIMESHEETS"));

        when(appUserRepository.findById("lead-1")).thenReturn(Optional.of(engLead));
        when(designationRepository.findById("ENG_LEAD")).thenReturn(Optional.of(leadDesig));
        when(appUserRepository.findByManagerId("lead-1")).thenReturn(List.of(modLead));
        when(appUserRepository.findByManagerId("mod-1")).thenReturn(List.of(sse));
        // Cycle: sse -> ase, and sse also points back to lead-1 and mod-1
        when(appUserRepository.findByManagerId("sse-1")).thenReturn(List.of(ase, engLead, modLead));

        ScopeContext scope = scopeService.resolveForUser("lead-1");

        assertThat(scope.orgWide()).isFalse();
        assertThat(scope.directReportIds()).containsExactly("mod-1");
        assertThat(scope.visibleUserIds()).containsExactlyInAnyOrder("lead-1", "mod-1", "sse-1", "ase-1");
        assertThat(scopeService.canAccessUser(scope, "ase-1")).isTrue();
        assertThat(scopeService.canAccessUser(scope, "unrelated")).isFalse();
    }

    @Test
    void resolveForUser_teamAndLedProjectsScope_includesReportingLineAndLedProjectMembers() {
        AppUser modLead = user("mod-1", "MODULE_LEAD", "ACTIVE", "loc-1", "lab-1");
        AppUser directReport = user("se-direct", "SE", "ACTIVE", "loc-1", "lab-1");
        Designation modDesig = designation("MODULE_LEAD", (short) 50, "TEAM_AND_LED_PROJECTS",
                List.of("ADD_TASKS", "ASSIGN_TASKS", "LOG_TIMESHEET"));

        when(appUserRepository.findById("mod-1")).thenReturn(Optional.of(modLead));
        when(designationRepository.findById("MODULE_LEAD")).thenReturn(Optional.of(modDesig));
        when(appUserRepository.findByManagerId("mod-1")).thenReturn(List.of(directReport));
        when(jdbcTemplate.queryForList("SELECT id FROM project WHERE lead_id = ?", String.class, "mod-1"))
                .thenReturn(List.of("proj-1", "proj-2"));
        when(jdbcTemplate.queryForList(
                "SELECT DISTINCT pm.user_id FROM project_member pm JOIN project p ON p.id = pm.project_id WHERE p.lead_id = ?",
                String.class, "mod-1"))
                .thenReturn(List.of("se-proj-member", "se-direct"));

        ScopeContext scope = scopeService.resolveForUser("mod-1");

        assertThat(scope.orgWide()).isFalse();
        assertThat(scope.ledProjectIds()).containsExactlyInAnyOrder("proj-1", "proj-2");
        assertThat(scope.directReportIds()).containsExactly("se-direct");
        assertThat(scope.visibleUserIds()).containsExactlyInAnyOrder("mod-1", "se-direct", "se-proj-member");
        assertThat(scopeService.canAccessUser(scope, "se-proj-member")).isTrue();
        assertThat(scopeService.canAccessUser(scope, "other-proj-user")).isFalse();
    }

    @Test
    void resolveForUser_teamAndLedProjectsScope_withoutJdbcTemplate_defaultsToEmptyProjectSets() {
        ScopeServiceImpl noJdbcService = new ScopeServiceImpl(appUserRepository, designationRepository);
        AppUser modLead = user("mod-1", "MODULE_LEAD", "ACTIVE", "loc-1", "lab-1");
        AppUser directReport = user("se-direct", "SE", "ACTIVE", "loc-1", "lab-1");
        Designation modDesig = designation("MODULE_LEAD", (short) 50, "TEAM_AND_LED_PROJECTS",
                List.of("ADD_TASKS"));

        when(appUserRepository.findById("mod-1")).thenReturn(Optional.of(modLead));
        when(designationRepository.findById("MODULE_LEAD")).thenReturn(Optional.of(modDesig));
        when(appUserRepository.findByManagerId("mod-1")).thenReturn(List.of(directReport));

        ScopeContext scope = noJdbcService.resolveForUser("mod-1");

        assertThat(scope.ledProjectIds()).isEmpty();
        assertThat(scope.visibleUserIds()).containsExactlyInAnyOrder("mod-1", "se-direct");
    }

    @Test
    void resolveForUser_ownScope_includesOnlyCaller() {
        AppUser se = user("se-1", "SE", "ACTIVE", "loc-1", "lab-1");
        Designation seDesig = designation("SE", (short) 20, "OWN",
                List.of("UPDATE_TASK_STATUS", "LOG_TIMESHEET", "VIEW_REPORTS"));

        when(appUserRepository.findById("se-1")).thenReturn(Optional.of(se));
        when(designationRepository.findById("SE")).thenReturn(Optional.of(seDesig));

        ScopeContext scope = scopeService.resolveForUser("se-1");

        assertThat(scope.orgWide()).isFalse();
        assertThat(scope.scopeLevel()).isEqualTo("OWN");
        assertThat(scope.visibleUserIds()).containsExactly("se-1");
        assertThat(scopeService.canAccessUser(scope, "se-1")).isTrue();
        assertThat(scopeService.canAccessUser(scope, "se-2")).isFalse();
    }

    // --- hasPermission ---

    @Test
    void hasPermission_checksScopePermissionsSafely() {
        ScopeContext scope = new ScopeContext(
                "u-1", "ENG_LEAD", (short) 60, "REPORTING_LINE",
                java.util.Set.of("MANAGE_PROJECTS", "VIEW_REPORTS"),
                "loc-1", "lab-1", false, java.util.Set.of("u-1"), java.util.Set.of(), java.util.Set.of());

        assertThat(scopeService.hasPermission(scope, "MANAGE_PROJECTS")).isTrue();
        assertThat(scopeService.hasPermission(scope, "MANAGE_LOCATIONS")).isFalse();
        assertThat(scopeService.hasPermission(scope, null)).isFalse();
        assertThat(scopeService.hasPermission(scope, "  ")).isFalse();
        assertThat(scopeService.hasPermission(null, "MANAGE_PROJECTS")).isFalse();
    }

    // --- canActOnRank ---

    @Test
    void canActOnRank_ceoCanActOnAnyTarget() {
        ScopeContext ceoScope = new ScopeContext(
                "ceo-1", "CEO", (short) 100, "ORG",
                java.util.Set.of(), null, null, true, java.util.Set.of(), java.util.Set.of(), java.util.Set.of());

        assertThat(scopeService.canActOnRank(ceoScope, "CTO")).isTrue();
        assertThat(scopeService.canActOnRank(ceoScope, "CEO")).isTrue();
    }

    @Test
    void canActOnRank_cooAndCtoSeniorityChecksAgainstPeerAndAsstPracticeHead() {
        ScopeContext cooScope = new ScopeContext(
                "coo-1", "COO", (short) 90, "ORG_BY_LOCATION",
                java.util.Set.of(), "loc-1", null, true, java.util.Set.of(), java.util.Set.of(), java.util.Set.of());
        ScopeContext ctoScope = new ScopeContext(
                "cto-1", "CTO", (short) 90, "BELOW_CTO",
                java.util.Set.of(), "loc-1", null, true, java.util.Set.of(), java.util.Set.of(), java.util.Set.of());
        ScopeContext aphScope = new ScopeContext(
                "aph-1", "ASST_PRACTICE_HEAD", (short) 40, "COE_LAB_AND_REPORTING_LINE",
                java.util.Set.of(), "loc-1", "lab-1", false, java.util.Set.of("aph-1"), java.util.Set.of(), java.util.Set.of());

        Designation ceo = designation("CEO", (short) 100, "ORG", List.of());
        Designation coo = designation("COO", (short) 90, "ORG_BY_LOCATION", List.of());
        Designation cto = designation("CTO", (short) 90, "BELOW_CTO", List.of());
        Designation coeHead = designation("COE_HEAD", (short) 70, "COE_LAB_AND_REPORTING_LINE", List.of());
        Designation aph = designation("ASST_PRACTICE_HEAD", (short) 40, "COE_LAB_AND_REPORTING_LINE", List.of());
        Designation se = designation("SE", (short) 20, "OWN", List.of());

        lenient().when(designationRepository.findById("CEO")).thenReturn(Optional.of(ceo));
        lenient().when(designationRepository.findById("COO")).thenReturn(Optional.of(coo));
        lenient().when(designationRepository.findById("CTO")).thenReturn(Optional.of(cto));
        lenient().when(designationRepository.findById("COE_HEAD")).thenReturn(Optional.of(coeHead));
        lenient().when(designationRepository.findById("ASST_PRACTICE_HEAD")).thenReturn(Optional.of(aph));
        lenient().when(designationRepository.findById("SE")).thenReturn(Optional.of(se));
        lenient().when(designationRepository.findById("UNKNOWN")).thenReturn(Optional.empty());

        // COO / CTO vs peers, higher, and lower ranks
        assertThat(scopeService.canActOnRank(cooScope, "CEO")).isFalse();
        assertThat(scopeService.canActOnRank(cooScope, "CTO")).isFalse();
        assertThat(scopeService.canActOnRank(ctoScope, "COO")).isFalse();
        assertThat(scopeService.canActOnRank(cooScope, "ASST_PRACTICE_HEAD")).isTrue();
        assertThat(scopeService.canActOnRank(ctoScope, "ASST_PRACTICE_HEAD")).isTrue();
        assertThat(scopeService.canActOnRank(ctoScope, "COE_HEAD")).isTrue();

        // ASST_PRACTICE_HEAD vs lower, equal, and higher ranks
        assertThat(scopeService.canActOnRank(aphScope, "SE")).isTrue();
        assertThat(scopeService.canActOnRank(aphScope, "ASST_PRACTICE_HEAD")).isFalse();
        assertThat(scopeService.canActOnRank(aphScope, "COE_HEAD")).isFalse();
        assertThat(scopeService.canActOnRank(aphScope, "CTO")).isFalse();

        // Edge cases
        assertThat(scopeService.canActOnRank(cooScope, "UNKNOWN")).isFalse();
        assertThat(scopeService.canActOnRank(cooScope, null)).isFalse();
        assertThat(scopeService.canActOnRank(cooScope, "")).isFalse();
        assertThat(scopeService.canActOnRank(null, "SE")).isFalse();
    }

    // --- Inactive caller & missing entities ---

    @Test
    void resolveForUser_inactiveCaller_throwsDisabledException() {
        AppUser inactive = user("u-inactive", "SE", "INACTIVE", "loc-1", "lab-1");
        when(appUserRepository.findById("u-inactive")).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> scopeService.resolveForUser("u-inactive"))
                .isInstanceOf(DisabledException.class)
                .hasMessage("You don't have access to LabOne");
    }

    @Test
    void resolveForUser_missingOrBlankUser_throwsResourceNotFound404() {
        when(appUserRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> scopeService.resolveForUser("missing"))
                .isInstanceOf(ResourceNotFoundException.class)
                .extracting(ex -> ((ResourceNotFoundException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        assertThatThrownBy(() -> scopeService.resolveForUser(" "))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void resolveForUser_missingDesignation_throwsResourceNotFound404() {
        AppUser active = user("u-1", "MISSING_CODE", "ACTIVE", "loc-1", "lab-1");
        when(appUserRepository.findById("u-1")).thenReturn(Optional.of(active));
        when(designationRepository.findById("MISSING_CODE")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> scopeService.resolveForUser("u-1"))
                .isInstanceOf(ResourceNotFoundException.class)
                .extracting(ex -> ((ResourceNotFoundException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --- assertCanAccessUser & assertInScope (AUTH-04 404 masking) ---

    @Test
    void assertCanAccessUser_outOfScope_throwsResourceNotFound404() {
        ScopeContext scope = new ScopeContext(
                "se-1", "SE", (short) 20, "OWN",
                java.util.Set.of(), "loc-1", "lab-1", false,
                java.util.Set.of("se-1"), java.util.Set.of(), java.util.Set.of());

        assertThatCode(() -> scopeService.assertCanAccessUser(scope, "se-1"))
                .doesNotThrowAnyException();

        assertThatThrownBy(() -> scopeService.assertCanAccessUser(scope, "se-2"))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(ex -> {
                    ResourceNotFoundException rnf = (ResourceNotFoundException) ex;
                    assertThat(rnf.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(rnf.getBody().getDetail()).isEqualTo("User se-2 not found");
                });
    }

    @Test
    void assertInScope_false_throwsResourceNotFound404() {
        assertThatCode(() -> scopeService.assertInScope(true, "Project", "proj-1"))
                .doesNotThrowAnyException();

        assertThatThrownBy(() -> scopeService.assertInScope(false, "Project", "proj-99"))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(ex -> {
                    ResourceNotFoundException rnf = (ResourceNotFoundException) ex;
                    assertThat(rnf.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(rnf.getBody().getDetail()).isEqualTo("Project proj-99 not found");
                });
    }

    private static AppUser user(String id, String designationCode, String status, String locationId, String coeLabId) {
        AppUser u = new AppUser();
        u.setId(id);
        u.setDesignationCode(designationCode);
        u.setStatus(status);
        u.setLocationId(locationId);
        u.setCoeLabId(coeLabId);
        return u;
    }

    private static Designation designation(String code, short rank, String scopeLevel, List<String> permissions) {
        return new Designation(code, code, rank, "HOME", false, scopeLevel, permissions);
    }
}
