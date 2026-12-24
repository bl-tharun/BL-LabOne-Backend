package com.bridgelabz.labone.service;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.TimesheetEntryRequest;
import com.bridgelabz.labone.dto.response.MeResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end integration tests for Timesheet Days & Entries against TiDB/MySQL + Flyway schema.
 */
class TimesheetIntegrationTest extends IntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    @Autowired
    private TimesheetService timesheetService;

    @Autowired
    private JwtEncoder appJwtEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mvc;
    private String seId;
    private String otherSeId;
    private String moduleLeadId;
    private String ceoId;
    private String projectId;
    private String otherProjectId;
    private String ledProjectId;
    private String ownTaskId;
    private String otherUserTaskId;
    private String otherProjectTaskId;
    private String blockedTaskId;
    private String inReviewTaskId;
    private String doneTaskId;
    private LocalDate workDate;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        seId = UUID.randomUUID().toString();
        otherSeId = UUID.randomUUID().toString();
        moduleLeadId = UUID.randomUUID().toString();
        ceoId = UUID.randomUUID().toString();
        projectId = UUID.randomUUID().toString();
        otherProjectId = UUID.randomUUID().toString();
        ledProjectId = UUID.randomUUID().toString();
        ownTaskId = UUID.randomUUID().toString();
        otherUserTaskId = UUID.randomUUID().toString();
        otherProjectTaskId = UUID.randomUUID().toString();
        blockedTaskId = UUID.randomUUID().toString();
        inReviewTaskId = UUID.randomUUID().toString();
        doneTaskId = UUID.randomUUID().toString();

        LocalDate todayIst = LocalDate.now(clock.withZone(AppConstants.ZONE_IST));
        workDate = todayIst.getDayOfWeek() == DayOfWeek.SUNDAY ? todayIst.minusDays(1) : todayIst;

        jdbc.update("""
                INSERT INTO app_user (id, email, full_name, designation_code, capacity_hours, status)
                VALUES (?, ?, 'SE Timesheet', 'SE', 40, 'ACTIVE')
                """, seId, "se.ts." + seId + "@example.test");
        jdbc.update("""
                INSERT INTO app_user (id, email, full_name, designation_code, capacity_hours, status)
                VALUES (?, ?, 'Other SE', 'SE', 40, 'ACTIVE')
                """, otherSeId, "other.se." + otherSeId + "@example.test");
        jdbc.update("""
                INSERT INTO app_user (id, email, full_name, designation_code, capacity_hours, status)
                VALUES (?, ?, 'Module Lead', 'MODULE_LEAD', 40, 'ACTIVE')
                """, moduleLeadId, "ml.ts." + moduleLeadId + "@example.test");
        jdbc.update("""
                INSERT INTO app_user (id, email, full_name, designation_code, capacity_hours, status)
                VALUES (?, ?, 'CEO User', 'CEO', 40, 'ACTIVE')
                """, ceoId, "ceo.ts." + ceoId + "@example.test");

        jdbc.update("""
                INSERT INTO project (id, name, type, lead_id, status, start_date, end_date, created_by)
                VALUES (?, ?, 'INTERNAL', ?, 'ACTIVE', ?, ?, ?)
                """, projectId, "Proj-" + projectId, ceoId, workDate.minusDays(5), workDate.plusDays(30), ceoId);
        jdbc.update("""
                INSERT INTO project (id, name, type, lead_id, status, start_date, end_date, created_by)
                VALUES (?, ?, 'INTERNAL', ?, 'ACTIVE', ?, ?, ?)
                """, otherProjectId, "OtherProj-" + otherProjectId, ceoId, workDate.minusDays(5), workDate.plusDays(30), ceoId);
        jdbc.update("""
                INSERT INTO project (id, name, type, lead_id, status, start_date, end_date, created_by)
                VALUES (?, ?, 'INTERNAL', ?, 'ACTIVE', ?, ?, ?)
                """, ledProjectId, "LedProj-" + ledProjectId, moduleLeadId, workDate.minusDays(5), workDate.plusDays(30), ceoId);

        jdbc.update("INSERT INTO project_member (project_id, user_id, role, planned_hours_week) VALUES (?, ?, 'Developer', 20)",
                projectId, seId);
        jdbc.update("INSERT INTO project_member (project_id, user_id, role, planned_hours_week) VALUES (?, ?, 'Developer', 20)",
                projectId, otherSeId);
        jdbc.update("INSERT INTO project_member (project_id, user_id, role, planned_hours_week) VALUES (?, ?, 'Developer', 20)",
                otherProjectId, otherSeId);

        insertTask(ownTaskId, projectId, "Own Task", seId, "TODO", null, null);
        insertTask(otherUserTaskId, projectId, "Peer Task", otherSeId, "TODO", null, null);
        insertTask(otherProjectTaskId, otherProjectId, "Secret Project Task", otherSeId, "TODO", null, null);
        insertTask(blockedTaskId, projectId, "Blocked Task", seId, "BLOCKED", "Waiting for spec", null);
        insertTask(inReviewTaskId, projectId, "Review Task", seId, "IN_REVIEW", null, null);
        insertTask(doneTaskId, projectId, "Done Task", seId, "DONE", null, workDate.minusDays(1));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        jdbc.update("DELETE FROM audit_log WHERE subject_user_id IN (?, ?, ?, ?) OR entity_id IN (?, ?, ?, ?, ?, ?)",
                seId, otherSeId, moduleLeadId, ceoId,
                ownTaskId, otherUserTaskId, otherProjectTaskId, blockedTaskId, inReviewTaskId, doneTaskId);
        jdbc.update("DELETE FROM timesheet_entry WHERE user_id IN (?, ?, ?, ?)", seId, otherSeId, moduleLeadId, ceoId);
        jdbc.update("DELETE FROM timesheet_day WHERE user_id IN (?, ?, ?, ?)", seId, otherSeId, moduleLeadId, ceoId);
        jdbc.update("DELETE FROM task_status_history WHERE task_id IN (?, ?, ?, ?, ?, ?)",
                ownTaskId, otherUserTaskId, otherProjectTaskId, blockedTaskId, inReviewTaskId, doneTaskId);
        jdbc.update("DELETE FROM task WHERE project_id IN (?, ?, ?)", projectId, otherProjectId, ledProjectId);
        jdbc.update("DELETE FROM project_member WHERE project_id IN (?, ?, ?)", projectId, otherProjectId, ledProjectId);
        jdbc.update("DELETE FROM project WHERE id IN (?, ?, ?)", projectId, otherProjectId, ledProjectId);
        jdbc.update("DELETE FROM app_user WHERE id IN (?, ?, ?, ?)", seId, otherSeId, moduleLeadId, ceoId);
    }

    @Test
    void fullLifecycleProjectWorkChecksTaskHistoryAuditAndResubmitClearsReview() throws Exception {
        String seToken = bearerFor(seId);

        String createResp = mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/entries")
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s","taskId":"%s",
                                 "minutes":120,"workStatus":"IN_PROGRESS","description":"Started API work"}
                                """.formatted(projectId, ownTaskId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.minutes").value(120))
                .andExpect(jsonPath("$.projectName").value("Proj-" + projectId))
                .andExpect(jsonPath("$.taskTitle").value("Own Task"))
                .andReturn().getResponse().getContentAsString();

        String entryId = objectMapper.readTree(createResp).get("id").asString();

        Map<String, Object> taskAfterAdd = jdbc.queryForMap(
                "SELECT status, version FROM task WHERE id = ?", ownTaskId);
        assertThat(taskAfterAdd.get("status")).isEqualTo("IN_PROGRESS");
        assertThat(((Number) taskAfterAdd.get("version")).intValue()).isEqualTo(1);

        Integer historyCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM task_status_history WHERE task_id = ? AND to_status = 'IN_PROGRESS'",
                Integer.class, ownTaskId);
        assertThat(historyCount).isEqualTo(1);

        Integer auditDayCreates = jdbc.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE entity_type = 'timesheet_day' AND action = 'CREATE' AND subject_user_id = ?",
                Integer.class, seId);
        Integer auditTaskUpdates = jdbc.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE entity_type = 'task' AND action = 'UPDATE' AND entity_id = ?",
                Integer.class, ownTaskId);
        assertThat(auditDayCreates).isEqualTo(1);
        assertThat(auditTaskUpdates).isEqualTo(1);

        // Update entry to COMPLETED -> IN_REVIEW
        mvc.perform(put("/api/v1/timesheet-entries/" + entryId)
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s","taskId":"%s",
                                 "minutes":180,"workStatus":"COMPLETED","description":"Finished API"}
                                """.formatted(projectId, ownTaskId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minutes").value(180));

        assertThat(jdbc.queryForObject("SELECT status FROM task WHERE id = ?", String.class, ownTaskId))
                .isEqualTo("IN_REVIEW");

        // Simulate manager returning the day with review note + returning the task to IN_PROGRESS
        jdbc.update("UPDATE task SET status = 'IN_PROGRESS' WHERE id = ?", ownTaskId);
        jdbc.update("""
                UPDATE timesheet_day
                   SET status = 'RETURNED', reviewer_id = ?, reviewed_at = CURRENT_TIMESTAMP, review_note = 'Fix note'
                 WHERE user_id = ? AND work_date = ?
                """, ceoId, seId, java.sql.Date.valueOf(workDate));

        // Typo fix keeping same taskId and COMPLETED workStatus must NOT move the task back to IN_REVIEW
        mvc.perform(put("/api/v1/timesheet-entries/" + entryId)
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s","taskId":"%s",
                                 "minutes":180,"workStatus":"COMPLETED","description":"Fixed typo in summary"}
                                """.formatted(projectId, ownTaskId)))
                .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT status FROM task WHERE id = ?", String.class, ownTaskId))
                .isEqualTo("IN_PROGRESS");

        // Resubmit clears old review fields and keeps entries in audit snapshots
        mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/submit")
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockers\":\"None\",\"nextPlan\":\"Code review\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.reviewerId").doesNotExist())
                .andExpect(jsonPath("$.reviewNote").doesNotExist());

        String submitBeforeData = jdbc.queryForObject(
                "SELECT before_data FROM audit_log WHERE entity_type = 'timesheet_day' AND action = 'SUBMIT' AND subject_user_id = ?",
                String.class, seId);
        assertThat(submitBeforeData).contains("Fixed typo in summary").contains("Fix note");

        mvc.perform(delete("/api/v1/timesheet-entries/" + entryId)
                        .header("Authorization", "Bearer " + seToken))
                .andExpect(status().isConflict());
    }

    @Test
    void projectMembershipAssigneeAndCrossUserGuardsAreEnforced() throws Exception {
        String seToken = bearerFor(seId);
        String otherSeToken = bearerFor(otherSeId);

        // Non-member of otherProjectId -> 404
        mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/entries")
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s","minutes":60,"description":"Unauthorized project"}
                                """.formatted(otherProjectId)))
                .andExpect(status().isNotFound());

        // Task belonging to a project caller is NOT in -> 404 (must not leak task existence via 422)
        mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/entries")
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s","taskId":"%s",
                                 "minutes":60,"description":"Probing another project's task"}
                                """.formatted(projectId, otherProjectTaskId)))
                .andExpect(status().isNotFound());

        // Member logging on someone else's task WITH workStatus -> 422
        mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/entries")
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s","taskId":"%s",
                                 "minutes":60,"workStatus":"BLOCKED","description":"Trying status change"}
                                """.formatted(projectId, otherUserTaskId)))
                .andExpect(status().isUnprocessableContent());

        // Member logging on someone else's task WITHOUT workStatus -> 201 and task unchanged
        String createdResp = mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/entries")
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s","taskId":"%s",
                                 "minutes":60,"description":"Helped peer with tests"}
                                """.formatted(projectId, otherUserTaskId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String seEntryId = objectMapper.readTree(createdResp).get("id").asString();

        assertThat(jdbc.queryForObject("SELECT status FROM task WHERE id = ?", String.class, otherUserTaskId))
                .isEqualTo("TODO");

        // Another user attempting PUT or DELETE on seId's entry -> 404
        mvc.perform(put("/api/v1/timesheet-entries/" + seEntryId)
                        .header("Authorization", "Bearer " + otherSeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"MEETING\",\"minutes\":60,\"description\":\"Tamper\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/timesheet-entries/" + seEntryId)
                        .header("Authorization", "Bearer " + otherSeToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void blockedTaskClearsReasonAndInReviewOrDoneStayUnchanged() throws Exception {
        String seToken = bearerFor(seId);

        // BLOCKED -> IN_PROGRESS clears blocked_reason while history keeps note
        mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/entries")
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s","taskId":"%s",
                                 "minutes":60,"workStatus":"IN_PROGRESS","description":"Spec received, resuming"}
                                """.formatted(projectId, blockedTaskId)))
                .andExpect(status().isCreated());

        Map<String, Object> unblocked = jdbc.queryForMap(
                "SELECT status, blocked_reason FROM task WHERE id = ?", blockedTaskId);
        assertThat(unblocked.get("status")).isEqualTo("IN_PROGRESS");
        assertThat(unblocked.get("blocked_reason")).isNull();

        // IN_REVIEW and DONE tasks stay untouched when entries specify workStatus
        mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/entries")
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s","taskId":"%s",
                                 "minutes":60,"workStatus":"BLOCKED","description":"Check review comment"}
                                """.formatted(projectId, inReviewTaskId)))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/entries")
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s","taskId":"%s",
                                 "minutes":60,"workStatus":"IN_PROGRESS","description":"Post-release check"}
                                """.formatted(projectId, doneTaskId)))
                .andExpect(status().isCreated());

        assertThat(jdbc.queryForObject("SELECT status FROM task WHERE id = ?", String.class, inReviewTaskId))
                .isEqualTo("IN_REVIEW");
        assertThat(jdbc.queryForObject("SELECT status FROM task WHERE id = ?", String.class, doneTaskId))
                .isEqualTo("DONE");
    }

    @Test
    void concurrentSavesPreserveExactDayTotalAndEnforce960MinuteLimit() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            // Concurrent first-day creates (300 + 300) -> both succeed cleanly, total_minutes = 600
            CountDownLatch ready1 = new CountDownLatch(2);
            CountDownLatch go1 = new CountDownLatch(1);
            Callable<Boolean> task300 = () -> {
                authenticateAs(seId, "SE", true);
                try {
                    ready1.countDown();
                    go1.await();
                    TimesheetEntryRequest req = new TimesheetEntryRequest();
                    req.setActivityType("MEETING");
                    req.setMinutes((short) 300);
                    req.setDescription("Concurrent sync");
                    timesheetService.addEntry(workDate, req);
                    return true;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            };
            Future<Boolean> f1 = pool.submit(task300);
            Future<Boolean> f2 = pool.submit(task300);
            ready1.await();
            go1.countDown();
            assertThat(f1.get()).isTrue();
            assertThat(f2.get()).isTrue();

            Integer totalAfterFirstRace = jdbc.queryForObject(
                    "SELECT total_minutes FROM timesheet_day WHERE user_id = ? AND work_date = ?",
                    Integer.class, seId, java.sql.Date.valueOf(workDate));
            assertThat(totalAfterFirstRace).isEqualTo(600);

            // Now day has 600; two concurrent +300 requests -> one succeeds (total 900), one fails > 960
            CountDownLatch ready2 = new CountDownLatch(2);
            CountDownLatch go2 = new CountDownLatch(1);
            Callable<String> taskCap = () -> {
                authenticateAs(seId, "SE", true);
                try {
                    ready2.countDown();
                    go2.await();
                    TimesheetEntryRequest req = new TimesheetEntryRequest();
                    req.setActivityType("MEETING");
                    req.setMinutes((short) 300);
                    req.setDescription("Concurrent cap check");
                    timesheetService.addEntry(workDate, req);
                    return "OK";
                } catch (Exception ex) {
                    return ex.getClass().getSimpleName();
                } finally {
                    SecurityContextHolder.clearContext();
                }
            };
            Future<String> c1 = pool.submit(taskCap);
            Future<String> c2 = pool.submit(taskCap);
            ready2.await();
            go2.countDown();

            List<String> outcomes = List.of(c1.get(), c2.get());
            assertThat(outcomes).containsExactlyInAnyOrder("OK", "BusinessRuleException");

            Integer finalDayTotal = jdbc.queryForObject(
                    "SELECT total_minutes FROM timesheet_day WHERE user_id = ? AND work_date = ?",
                    Integer.class, seId, java.sql.Date.valueOf(workDate));
            Integer summedEntries = jdbc.queryForObject(
                    "SELECT COALESCE(SUM(minutes), 0) FROM timesheet_entry WHERE user_id = ? AND work_date = ?",
                    Integer.class, seId, java.sql.Date.valueOf(workDate));
            assertThat(finalDayTotal).isEqualTo(900);
            assertThat(summedEntries).isEqualTo(900);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void nonLoggingCeoGets403() throws Exception {
        mvc.perform(get("/api/v1/timesheets/me")
                        .header("Authorization", "Bearer " + bearerFor(ceoId)))
                .andExpect(status().isForbidden());
    }

    @Test
    void moduleLeadCanLogTimeOnLedProjectWithoutMembership() throws Exception {
        String mlToken = bearerFor(moduleLeadId);

        mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/entries")
                        .header("Authorization", "Bearer " + mlToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s",
                                 "minutes":90,"description":"Reviewed sprint architecture"}
                                """.formatted(ledProjectId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectName").value("LedProj-" + ledProjectId));
    }

    @Test
    void returnedDayDescriptionEditSucceedsAfterTaskReassignmentAndLeavingProject() throws Exception {
        String seToken = bearerFor(seId);

        String createResp = mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/entries")
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s","taskId":"%s",
                                 "minutes":120,"workStatus":"COMPLETED","description":"Initial summary"}
                                """.formatted(projectId, ownTaskId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String entryId = objectMapper.readTree(createResp).get("id").asString();

        // Manager returns the day, reassigns the task to otherSeId, and removes seId from the project.
        jdbc.update("""
                UPDATE timesheet_day
                   SET status = 'RETURNED', reviewer_id = ?, reviewed_at = CURRENT_TIMESTAMP, review_note = 'Expand summary'
                 WHERE user_id = ? AND work_date = ?
                """, ceoId, seId, java.sql.Date.valueOf(workDate));
        jdbc.update("UPDATE task SET assignee_id = ?, status = 'IN_PROGRESS' WHERE id = ?", otherSeId, ownTaskId);
        jdbc.update("DELETE FROM project_member WHERE project_id = ? AND user_id = ?", projectId, seId);

        // Changing description only keeps unchanged project/task/workStatus -> 200 OK
        mvc.perform(put("/api/v1/timesheet-entries/" + entryId)
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s","taskId":"%s",
                                 "minutes":120,"workStatus":"COMPLETED","description":"Detailed returned summary"}
                                """.formatted(projectId, ownTaskId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Detailed returned summary"));

        assertThat(jdbc.queryForObject("SELECT status FROM task WHERE id = ?", String.class, ownTaskId))
                .isEqualTo("IN_PROGRESS");

        // Attempting to change workStatus while no longer assignee -> 422
        mvc.perform(put("/api/v1/timesheet-entries/" + entryId)
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"PROJECT_WORK","projectId":"%s","taskId":"%s",
                                 "minutes":120,"workStatus":"BLOCKED","description":"Attempted status change"}
                                """.formatted(projectId, ownTaskId)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void concurrentDeletesOfSameEntry_oneGets204AndOtherGets404() throws Exception {
        String seToken = bearerFor(seId);

        String createResp = mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/entries")
                        .header("Authorization", "Bearer " + seToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"MEETING\",\"minutes\":60,\"description\":\"Double click test\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String entryId = objectMapper.readTree(createResp).get("id").asString();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);
            Callable<Integer> deleteTask = () -> {
                ready.countDown();
                go.await();
                return mvc.perform(delete("/api/v1/timesheet-entries/" + entryId)
                                .header("Authorization", "Bearer " + seToken))
                        .andReturn().getResponse().getStatus();
            };

            Future<Integer> first = pool.submit(deleteTask);
            Future<Integer> second = pool.submit(deleteTask);
            ready.await();
            go.countDown();

            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(204, 404);

            Integer remaining = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM timesheet_entry WHERE id = ?", Integer.class, entryId);
            Integer dayTotal = jdbc.queryForObject(
                    "SELECT total_minutes FROM timesheet_day WHERE user_id = ? AND work_date = ?",
                    Integer.class, seId, java.sql.Date.valueOf(workDate));
            assertThat(remaining).isEqualTo(0);
            assertThat(dayTotal).isEqualTo(0);
        } finally {
            pool.shutdownNow();
        }
    }

    private String bearerFor(String userId) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(userId).issuedAt(now).expiresAt(now.plus(Duration.ofHours(1))).build();
        return appJwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private void insertTask(
            String id, String projId, String title, String assigneeId,
            String status, String blockedReason, LocalDate completedOn) {
        jdbc.update("""
                INSERT INTO task (id, project_id, title, assignee_id, status, priority, due_date, estimate_hours, blocked_reason, completed_on, created_by, version)
                VALUES (?, ?, ?, ?, ?, 'MEDIUM', ?, 8.0, ?, ?, ?, 0)
                """, id, projId, title, assigneeId, status,
                java.sql.Date.valueOf(workDate.plusDays(5)), blockedReason,
                completedOn != null ? java.sql.Date.valueOf(completedOn) : null, ceoId);
    }

    private void authenticateAs(String userId, String role, boolean logsTime) {
        MeResponse me = new MeResponse(
                userId, role, role.toLowerCase() + "@example.test",
                new MeResponse.DesignationSummary(role, role, (short) 20, logsTime),
                new MeResponse.ScopeSummary("OWN", "Own", null, null),
                "my-day");
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                me, "token", List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
