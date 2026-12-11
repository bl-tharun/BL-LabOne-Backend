package com.bridgelabz.labone.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.DesignationRepository;
import java.time.Duration;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Integration tests for {@link ScopeService} and V3 designation scope/permissions on real TiDB (BLO-10).
 */
class ScopeServiceIntegrationTest extends IntegrationTest {

    private static final String LOC_BLR = "e11d9569-f075-11f1-95c0-d6fb7ec8ddca";
    private static final String LOC_CHT = "e11d9aee-f075-11f1-95c0-d6fb7ec8ddca";
    private static final String LOC_SRM = "e11d9b11-f075-11f1-95c0-d6fb7ec8ddca";

    private static final String COE_CHT = "2e85e267-f07c-11f1-83a0-0630e78fb6d3";
    private static final String COE_SRM = "2e85e83b-f07c-11f1-83a0-0630e78fb6d3";

    @Autowired
    private ScopeService scopeService;

    @Autowired
    private DesignationRepository designationRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Autowired
    private JwtEncoder appJwtEncoder;

    @Test
    void designationRepositoryLoadsScopeLevelAndPermissionsFromV3() {
        assertDesignationScope("CEO", "ORG",
                List.of("MANAGE_LOCATIONS", "MANAGE_COE_LABS", "MANAGE_PEOPLE", "VIEW_AUDIT_LOG"));
        assertDesignationScope("COO", "ORG_BY_LOCATION",
                List.of("MANAGE_LOCATIONS", "MANAGE_PEOPLE", "VIEW_AUDIT_LOG"));
        assertDesignationScope("CTO", "BELOW_CTO",
                List.of("MANAGE_COE_LABS", "MANAGE_PEOPLE", "VIEW_AUDIT_LOG"));
        assertDesignationScope("COE_HEAD", "COE_LAB_AND_REPORTING_LINE",
                List.of("MANAGE_PEOPLE", "MANAGE_PROJECTS", "APPROVE_TIMESHEETS", "VIEW_AUDIT_LOG"));
        assertDesignationScope("ASST_PRACTICE_HEAD", "COE_LAB_AND_REPORTING_LINE",
                List.of("MANAGE_PEOPLE", "MANAGE_PROJECTS"));
        assertDesignationScope("ENG_LEAD", "REPORTING_LINE",
                List.of("MANAGE_PROJECTS", "ADD_TASKS", "ASSIGN_TASKS", "APPROVE_TIMESHEETS"));
        assertDesignationScope("MODULE_LEAD", "TEAM_AND_LED_PROJECTS",
                List.of("ADD_TASKS", "ASSIGN_TASKS", "LOG_TIMESHEET", "APPROVE_TIMESHEETS"));
        assertDesignationScope("SE", "OWN",
                List.of("UPDATE_TASK_STATUS", "LOG_TIMESHEET", "VIEW_REPORTS"));

        Designation se = designationRepository.findById("SE").orElseThrow();
        assertThat(se.getPermissions())
                .containsExactlyInAnyOrder("UPDATE_TASK_STATUS", "LOG_TIMESHEET", "VIEW_REPORTS");
    }

    @Test
    void resolveForUserAndAssertCanAccessUserEnforceScopeAcrossCoELabsAndReportingLines() {
        String runTag = UUID.randomUUID().toString().substring(0, 8);
        List<String> createdUserIds = new ArrayList<>();
        String ledProjectId = UUID.randomUUID().toString();
        boolean projectCreated = false;

        try {
            AppUser ceo = saveUser("ceo-" + runTag + "@example.com", "Test CEO", "CEO", LOC_BLR, null, null, createdUserIds);
            AppUser coo = saveUser("coo-" + runTag + "@example.com", "Test COO", "COO", LOC_BLR, null, null, createdUserIds);
            AppUser coeHeadCht = saveUser("coe-head-cht-" + runTag + "@example.com", "Test CoE Head", "COE_HEAD", LOC_CHT, COE_CHT, null, createdUserIds);
            AppUser engLeadCht = saveUser("eng-lead-cht-" + runTag + "@example.com", "Test Eng Lead", "ENG_LEAD", LOC_CHT, COE_CHT, coeHeadCht.getId(), createdUserIds);
            AppUser seChtReport = saveUser("se-cht-report-" + runTag + "@example.com", "Test SE Report", "SE", LOC_CHT, COE_CHT, engLeadCht.getId(), createdUserIds);
            AppUser seChtPeer = saveUser("se-cht-peer-" + runTag + "@example.com", "Test SE Peer", "SE", LOC_CHT, COE_CHT, null, createdUserIds);
            AppUser moduleLeadSrm = saveUser("mod-lead-srm-" + runTag + "@example.com", "Test Module Lead", "MODULE_LEAD", LOC_SRM, COE_SRM, coeHeadCht.getId(), createdUserIds);
            AppUser seSrmMember = saveUser("se-srm-member-" + runTag + "@example.com", "Test SE SRM", "SE", LOC_SRM, COE_SRM, null, createdUserIds);
            AppUser seSrmInactive = saveUser("se-srm-inactive-" + runTag + "@example.com", "Test SE Inactive", "SE", LOC_SRM, COE_SRM, null, createdUserIds);
            seSrmInactive.setStatus("INACTIVE");
            appUserRepository.save(seSrmInactive);

            jdbcTemplate.update(
                    "INSERT INTO project (id, name, type, coe_lab_id, lead_id, status, start_date, end_date, created_by) "
                            + "VALUES (?, ?, 'INTERNAL', ?, ?, 'ACTIVE', '2026-01-01', '2026-12-31', ?)",
                    ledProjectId, "Scope IT Project " + runTag, COE_SRM, moduleLeadSrm.getId(), ceo.getId());
            projectCreated = true;

            jdbcTemplate.update(
                    "INSERT INTO project_member (project_id, user_id, role, planned_hours_week, added_by) "
                            + "VALUES (?, ?, 'Developer', 20, ?)",
                    ledProjectId, seSrmMember.getId(), moduleLeadSrm.getId());

            // 1. CEO: ORG scope -> orgWide=true, can access any user
            ScopeContext ceoScope = scopeService.resolveForUser(ceo.getId());
            assertThat(ceoScope.scopeLevel()).isEqualTo("ORG");
            assertThat(ceoScope.orgWide()).isTrue();
            assertThat(ceoScope.visibleUserIds()).isEmpty();
            assertThatCode(() -> scopeService.assertCanAccessUser(ceoScope, seSrmMember.getId()))
                    .doesNotThrowAnyException();

            // 2. COO: org-wide access, grouped by location in the UI
            ScopeContext cooScope = scopeService.resolveForUser(coo.getId());
            assertThat(cooScope.scopeLevel()).isEqualTo("ORG_BY_LOCATION");
            assertThat(cooScope.orgWide()).isTrue();
            assertThat(cooScope.visibleUserIds()).isEmpty();
            assertThatCode(() -> scopeService.assertCanAccessUser(cooScope, seChtPeer.getId()))
                    .doesNotThrowAnyException();
            assertThatCode(() -> scopeService.assertCanAccessUser(cooScope, seSrmInactive.getId()))
                    .doesNotThrowAnyException();

            // 3. COE_HEAD: sees own CoE lab (including seChtPeer) + reporting line (including cross-lab moduleLeadSrm)
            ScopeContext coeHeadScope = scopeService.resolveForUser(coeHeadCht.getId());
            assertThat(coeHeadScope.scopeLevel()).isEqualTo("COE_LAB_AND_REPORTING_LINE");
            assertThat(coeHeadScope.orgWide()).isFalse();
            assertThat(coeHeadScope.visibleUserIds()).containsExactlyInAnyOrder(
                    coeHeadCht.getId(),
                    engLeadCht.getId(),
                    seChtReport.getId(),
                    seChtPeer.getId(),
                    moduleLeadSrm.getId());
            assertThatCode(() -> scopeService.assertCanAccessUser(coeHeadScope, seChtPeer.getId()))
                    .doesNotThrowAnyException();
            assertThatCode(() -> scopeService.assertCanAccessUser(coeHeadScope, moduleLeadSrm.getId()))
                    .doesNotThrowAnyException();
            assertNotFoundOnOutOfScopeAccess(coeHeadScope, seSrmMember.getId());
            assertNotFoundOnOutOfScopeAccess(coeHeadScope, ceo.getId());

            // 4. ENG_LEAD: sees self + reporting line only (not same-CoE peer outside reporting line)
            ScopeContext engLeadScope = scopeService.resolveForUser(engLeadCht.getId());
            assertThat(engLeadScope.scopeLevel()).isEqualTo("REPORTING_LINE");
            assertThat(engLeadScope.visibleUserIds()).containsExactlyInAnyOrder(
                    engLeadCht.getId(), seChtReport.getId());
            assertThatCode(() -> scopeService.assertCanAccessUser(engLeadScope, seChtReport.getId()))
                    .doesNotThrowAnyException();
            assertNotFoundOnOutOfScopeAccess(engLeadScope, seChtPeer.getId());
            assertNotFoundOnOutOfScopeAccess(engLeadScope, coeHeadCht.getId());

            // 5. MODULE_LEAD: sees self + led project members
            ScopeContext moduleLeadScope = scopeService.resolveForUser(moduleLeadSrm.getId());
            assertThat(moduleLeadScope.scopeLevel()).isEqualTo("TEAM_AND_LED_PROJECTS");
            assertThat(moduleLeadScope.ledProjectIds()).containsExactly(ledProjectId);
            assertThat(moduleLeadScope.visibleUserIds()).containsExactlyInAnyOrder(
                    moduleLeadSrm.getId(), seSrmMember.getId());
            assertThatCode(() -> scopeService.assertCanAccessUser(moduleLeadScope, seSrmMember.getId()))
                    .doesNotThrowAnyException();
            assertNotFoundOnOutOfScopeAccess(moduleLeadScope, seChtReport.getId());

            // 6. SE: OWN scope -> self only
            ScopeContext seScope = scopeService.resolveForUser(seChtReport.getId());
            assertThat(seScope.scopeLevel()).isEqualTo("OWN");
            assertThat(seScope.visibleUserIds()).containsExactly(seChtReport.getId());
            assertThatCode(() -> scopeService.assertCanAccessUser(seScope, seChtReport.getId()))
                    .doesNotThrowAnyException();
            assertNotFoundOnOutOfScopeAccess(seScope, engLeadCht.getId());
        } finally {
            if (projectCreated) {
                jdbcTemplate.update("DELETE FROM project_member WHERE project_id = ?", ledProjectId);
                jdbcTemplate.update("DELETE FROM project WHERE id = ?", ledProjectId);
            }
            if (!createdUserIds.isEmpty()) {
                String placeholders = String.join(",", Collections.nCopies(createdUserIds.size(), "?"));
                Object[] ids = createdUserIds.toArray();
                jdbcTemplate.update("UPDATE app_user SET manager_id = NULL WHERE id IN (" + placeholders + ")", ids);
                jdbcTemplate.update("DELETE FROM app_user WHERE id IN (" + placeholders + ")", ids);
            }
        }
    }

    @Test
    void httpGetUser_enforcesScopeWithBearerJwt() throws Exception {
        String runTag = UUID.randomUUID().toString().substring(0, 8);
        List<String> createdUserIds = new ArrayList<>();

        try {
            AppUser ceo = saveUser("http-ceo-" + runTag + "@example.com", "HTTP CEO", "CEO", LOC_BLR, null, null, createdUserIds);
            AppUser cto = saveUser("http-cto-" + runTag + "@example.com", "HTTP CTO", "CTO", LOC_BLR, null, null, createdUserIds);
            AppUser se = saveUser("http-se-" + runTag + "@example.com", "HTTP SE", "SE", LOC_CHT, COE_CHT, null, createdUserIds);

            String ctoToken = bearerFor(cto.getId());

            mockMvc.perform(get(AppConstants.APP_USER_API + "/" + se.getId())
                            .header("Authorization", "Bearer " + ctoToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(se.getId()));

            mockMvc.perform(get(AppConstants.APP_USER_API + "/" + ceo.getId())
                            .header("Authorization", "Bearer " + ctoToken))
                    .andExpect(status().isNotFound());
        } finally {
            if (!createdUserIds.isEmpty()) {
                String placeholders = String.join(",", Collections.nCopies(createdUserIds.size(), "?"));
                Object[] ids = createdUserIds.toArray();
                jdbcTemplate.update("UPDATE app_user SET manager_id = NULL WHERE id IN (" + placeholders + ")", ids);
                jdbcTemplate.update("DELETE FROM app_user WHERE id IN (" + placeholders + ")", ids);
            }
        }
    }

    private String bearerFor(String userId) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(userId).issuedAt(now).expiresAt(now.plus(Duration.ofHours(1))).build();
        return appJwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private void assertDesignationScope(String code, String expectedScopeLevel, List<String> expectedPermissions) {
        Designation designation = designationRepository.findById(code).orElseThrow();
        assertThat(designation.getScopeLevel()).isEqualTo(expectedScopeLevel);
        assertThat(designation.getPermissions()).containsAll(expectedPermissions);
    }

    private AppUser saveUser(
            String email,
            String fullName,
            String designationCode,
            String locationId,
            String coeLabId,
            String managerId,
            List<String> createdUserIds) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setFullName(fullName);
        user.setDesignationCode(designationCode);
        user.setLocationId(locationId);
        user.setCoeLabId(coeLabId);
        user.setManagerId(managerId);
        user.setStatus("ACTIVE");
        AppUser saved = appUserRepository.save(user);
        createdUserIds.add(saved.getId());
        return saved;
    }

    private void assertNotFoundOnOutOfScopeAccess(ScopeContext scope, String outOfScopeUserId) {
        assertThatThrownBy(() -> scopeService.assertCanAccessUser(scope, outOfScopeUserId))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(ex -> assertThat(((ResourceNotFoundException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }
}
