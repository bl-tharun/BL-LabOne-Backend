package com.bridgelabz.labone.dashboard.laboverview;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardResponse.EngineerWorkloadRow;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CoeHeadDashboardIntegrationTest extends IntegrationTest {

    private static final String LOCATION = "e11d9b11-f075-11f1-95c0-d6fb7ec8ddca";
    private static final LocalDate TUESDAY = LocalDate.of(2026, 12, 1);

    @Autowired
    private CoeHeadDashboardService service;

    @Autowired
    private JdbcTemplate jdbc;

    private String headedLab;
    private String profileLab;
    private String head;
    private String engineer;

    @BeforeEach
    void setUp() {
        headedLab = insertLab();
        profileLab = insertLab();
        head = insertUser("COE_HEAD", profileLab);
        engineer = insertUser("SE", headedLab);
        jdbc.update("UPDATE coe_lab SET head_user_id = ? WHERE id = ?", head, headedLab);

        insertProjectWithOverdueTask("ACTIVE", 30);
        insertProjectWithOverdueTask("ON_HOLD", 20);
        insertProjectWithOverdueTask("PLANNING", 10);
        insertProjectWithOverdueTask("COMPLETED", 5);
        insertTask(null); // a task without a project counts
        jdbc.update("INSERT INTO timesheet_day (id, user_id, work_date, status) VALUES (?, ?, ?, 'SUBMITTED')",
                UUID.randomUUID().toString(), engineer, TUESDAY);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        jdbc.update("DELETE FROM timesheet_day WHERE user_id = ?", engineer);
        jdbc.update("DELETE FROM task WHERE created_by = ?", head);
        jdbc.update("DELETE FROM project_member WHERE user_id = ?", engineer);
        jdbc.update("DELETE FROM project WHERE created_by = ?", head);
        jdbc.update("UPDATE coe_lab SET head_user_id = NULL WHERE id = ?", headedLab);
        jdbc.update("DELETE FROM app_user WHERE id IN (?, ?)", head, engineer);
        jdbc.update("DELETE FROM coe_lab WHERE id IN (?, ?)", headedLab, profileLab);
    }

    @Test
    void countsOnlyActiveProjectsOfTheLabTheCallerHeads() {
        signInAsHead();

        CoeHeadDashboardResponse result = service.getDashboard(TUESDAY, null);

        assertThat(result.coeLabId()).isEqualTo(headedLab);
        assertThat(result.openTasksCount()).isEqualTo(2L);
        assertThat(result.overdueTasksCount()).isEqualTo(2L);
        assertThat(result.dailyLogsClosedCount()).isEqualTo(1L);
        assertThat(result.workloadByEngineer()).hasSize(1);
        EngineerWorkloadRow row = result.workloadByEngineer().get(0);
        assertThat(row.plannedHoursWeek().projectsHours()).isEqualTo(30);
        assertThat(row.projectsCount()).isEqualTo(1L);
        assertThat(row.openTasksCount()).isEqualTo(2L);
        assertThat(row.flag()).isEqualTo("NORMAL");
    }

    @Test
    void anotherLabIsNotFound() {
        signInAsHead();

        assertThatThrownBy(() -> service.getDashboard(TUESDAY, profileLab))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private String insertLab() {
        String id = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO coe_lab (id, code, name, university, location_id) VALUES (?, ?, ?, 'Test', ?)",
                id, "T-" + id.substring(0, 8), "Test lab " + id, LOCATION);
        return id;
    }

    private String insertUser(String designationCode, String coeLabId) {
        String id = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO app_user (id, email, full_name, designation_code, location_id, coe_lab_id, capacity_hours)
                VALUES (?, ?, ?, ?, ?, ?, 40)
                """, id, id + "@example.test", "Test " + designationCode, designationCode, LOCATION, coeLabId);
        return id;
    }

    private void insertProjectWithOverdueTask(String status, int plannedHours) {
        String id = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO project (id, name, coe_lab_id, lead_id, status, start_date, end_date, created_by)
                VALUES (?, ?, ?, ?, ?, '2026-01-01', '2027-12-31', ?)
                """, id, "Test " + id, headedLab, head, status, head);
        jdbc.update("INSERT INTO project_member (project_id, user_id, planned_hours_week) VALUES (?, ?, ?)",
                id, engineer, plannedHours);
        insertTask(id);
    }

    private void insertTask(String projectId) {
        jdbc.update("""
                INSERT INTO task (id, project_id, title, assignee_id, due_date, created_by)
                VALUES (?, ?, 'Test task', ?, '2026-01-31', ?)
                """, UUID.randomUUID().toString(), projectId, engineer, head);
    }

    private void signInAsHead() {
        MeResponse me = new MeResponse(head, "Test COE_HEAD", head + "@example.test",
                new MeResponse.DesignationSummary("COE_HEAD", "CoE Lab Head", (short) 70, false),
                new MeResponse.ScopeSummary("COE_LAB_AND_REPORTING_LINE", "Lab", LOCATION, profileLab),
                "approvals");
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                me, "token", List.of(new SimpleGrantedAuthority("ROLE_COE_HEAD"))));
    }
}
