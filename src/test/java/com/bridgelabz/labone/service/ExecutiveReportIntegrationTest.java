package com.bridgelabz.labone.service;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.response.MeResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end integration tests for Executive Reports against real TiDB/MySQL + Flyway schema.
 */
class ExecutiveReportIntegrationTest extends IntegrationTest {

    private static final String LOC_BLR = "e11d9569-f075-11f1-95c0-d6fb7ec8ddca";
    private static final String LOC_CHN = "e11d9b11-f075-11f1-95c0-d6fb7ec8ddca";
    private static final String COE_SRM = "2e85e83b-f07c-11f1-83a0-0630e78fb6d3";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    private MockMvc mvc;
    private String ceoId;
    private String ctoId;
    private String engWithWorkId;
    private String engEmptyId;
    private String inactiveUserId;
    private String projectAId;
    private String projectBId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        ceoId = UUID.randomUUID().toString();
        ctoId = UUID.randomUUID().toString();
        engWithWorkId = UUID.randomUUID().toString();
        engEmptyId = UUID.randomUUID().toString();
        inactiveUserId = UUID.randomUUID().toString();
        projectAId = UUID.randomUUID().toString();
        projectBId = UUID.randomUUID().toString();

        insertUser(ceoId, "ceo.rpt@example.test", "CEO Report", "CEO", null, null, 40, "ACTIVE");
        insertUser(ctoId, "cto.rpt@example.test", "CTO Report", "CTO", null, null, 40, "ACTIVE");
        insertUser(engWithWorkId, "eng1.rpt@example.test", "Eng One", "SE", LOC_CHN, COE_SRM, 40, "ACTIVE");
        insertUser(engEmptyId, "eng2.rpt@example.test", "Eng Two", "ASE", LOC_BLR, null, 40, "ACTIVE");
        insertUser(inactiveUserId, "inactive.rpt@example.test", "Inactive User", "SE", LOC_CHN, COE_SRM, 40, "INACTIVE");

        LocalDate today = LocalDate.now(clock.withZone(AppConstants.ZONE_IST));
        jdbc.update("""
                INSERT INTO project (id, name, type, coe_lab_id, lead_id, status, start_date, end_date, created_by)
                VALUES (?, ?, 'INTERNAL', ?, ?, 'ACTIVE', ?, ?, ?)
                """, projectAId, "Proj-A-" + projectAId, COE_SRM, ctoId, today.minusDays(10), today.plusDays(20), ceoId);
        jdbc.update("""
                INSERT INTO project (id, name, type, coe_lab_id, lead_id, status, start_date, end_date, created_by)
                VALUES (?, ?, 'INTERNAL', ?, ?, 'ACTIVE', ?, ?, ?)
                """, projectBId, "Proj-B-" + projectBId, COE_SRM, ctoId, today.minusDays(10), today.plusDays(20), ceoId);

        // Two projects + three tasks + two timesheet entries for engWithWorkId (verifies no duplicate-JOIN inflation)
        jdbc.update("INSERT INTO project_member (project_id, user_id, role, planned_hours_week) VALUES (?, ?, 'Developer', 12)",
                projectAId, engWithWorkId);
        jdbc.update("INSERT INTO project_member (project_id, user_id, role, planned_hours_week) VALUES (?, ?, 'Developer', 8)",
                projectBId, engWithWorkId);

        for (int i = 0; i < 3; i++) {
            jdbc.update("""
                    INSERT INTO task (id, project_id, title, assignee_id, status, priority, due_date, estimate_hours, created_by)
                    VALUES (?, ?, ?, ?, 'TODO', 'MEDIUM', ?, 4.0, ?)
                    """, UUID.randomUUID().toString(), projectAId, "Task-" + i, engWithWorkId,
                    i == 0 ? today.minusDays(2) : today.plusDays(3), ctoId);
        }

        String tsDayId = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO timesheet_day (id, user_id, work_date, status, total_minutes)
                VALUES (?, ?, ?, 'SUBMITTED', 300)
                """, tsDayId, engWithWorkId, today);
        jdbc.update("""
                INSERT INTO timesheet_entry (id, timesheet_day_id, user_id, work_date, activity_type, project_id, minutes, description)
                VALUES (?, ?, ?, ?, 'PROJECT_WORK', ?, 180, 'Feature coding')
                """, UUID.randomUUID().toString(), tsDayId, engWithWorkId, today, projectAId);
        jdbc.update("""
                INSERT INTO timesheet_entry (id, timesheet_day_id, user_id, work_date, activity_type, project_id, minutes, description)
                VALUES (?, ?, ?, ?, 'CLASS', NULL, 120, 'Java session')
                """, UUID.randomUUID().toString(), tsDayId, engWithWorkId, today);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        jdbc.update("DELETE FROM timesheet_entry WHERE user_id IN (?, ?)", engWithWorkId, engEmptyId);
        jdbc.update("DELETE FROM timesheet_day WHERE user_id IN (?, ?)", engWithWorkId, engEmptyId);
        jdbc.update("DELETE FROM task WHERE project_id IN (?, ?)", projectAId, projectBId);
        jdbc.update("DELETE FROM project_member WHERE project_id IN (?, ?)", projectAId, projectBId);
        jdbc.update("DELETE FROM project WHERE id IN (?, ?)", projectAId, projectBId);
        jdbc.update("DELETE FROM app_user WHERE id IN (?, ?, ?, ?, ?)",
                ceoId, ctoId, engWithWorkId, engEmptyId, inactiveUserId);
    }

    @Test
    void headcountAndDrilldownWorkWithCombinedFiltersAndAllLocations() throws Exception {
        authenticateAs(ceoId, "CEO");

        mvc.perform(get("/api/v1/reports/executive/headcount")
                        .param("locationCode", "SRM-COE")
                        .param("coeCode", "SRM-COE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeesOverall").value(1))
                .andExpect(jsonPath("$.outsideCoesCount").value(0));

        mvc.perform(get("/api/v1/reports/executive/headcount/employees")
                        .param("locationCode", AppConstants.NO_LOCATION_CODE)
                        .param("outsideCoe", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2));
    }

    @Test
    void workloadPreventsDuplicateJoinInflationAndIncludesUsersWithoutActivity() throws Exception {
        authenticateAs(ceoId, "CEO");

        mvc.perform(get("/api/v1/reports/executive/workload")
                        .param("q", "eng1.rpt@example.test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].plannedHoursWeek").value(20))
                .andExpect(jsonPath("$.content[0].actualHours").value(5.0))
                .andExpect(jsonPath("$.content[0].classHours").value(2.0))
                .andExpect(jsonPath("$.content[0].classSessions").value(1))
                .andExpect(jsonPath("$.content[0].activeProjectsCount").value(2))
                .andExpect(jsonPath("$.content[0].openTasksCount").value(3));

        mvc.perform(get("/api/v1/reports/executive/workload")
                        .param("q", "eng2.rpt@example.test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].plannedHoursWeek").value(0))
                .andExpect(jsonPath("$.content[0].actualHours").value(0.0))
                .andExpect(jsonPath("$.content[0].activeProjectsCount").value(0))
                .andExpect(jsonPath("$.content[0].openTasksCount").value(0));
    }

    @Test
    void ctoCannotDrillDownIntoCeoDesignation() throws Exception {
        authenticateAs(ctoId, "CTO");

        mvc.perform(get("/api/v1/reports/executive/headcount/employees")
                        .param("designationCode", "CEO"))
                .andExpect(status().isNotFound());
    }

    private void insertUser(
            String id, String email, String fullName, String designationCode,
            String locationId, String coeLabId, int capacityHours, String status) {
        jdbc.update("""
                INSERT INTO app_user (id, email, full_name, designation_code, location_id, coe_lab_id, capacity_hours, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, email, fullName, designationCode, locationId, coeLabId, capacityHours, status);
    }

    private void authenticateAs(String userId, String role) {
        MeResponse me = new MeResponse(
                userId, role, role.toLowerCase() + "@example.test",
                new MeResponse.DesignationSummary(role, role, (short) 100, false),
                new MeResponse.ScopeSummary("ORG", "All", null, null),
                "overview");
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                me, "token", List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
