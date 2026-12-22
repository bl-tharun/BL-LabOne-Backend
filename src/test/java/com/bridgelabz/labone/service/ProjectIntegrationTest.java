package com.bridgelabz.labone.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.response.MeResponse;
import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Projects API on real TiDB (BLO-25): who sees and manages which project through ScopeService (BLO-10), members taken
 * from the People data (BLO-15), and the KPI queries.
 */
class ProjectIntegrationTest extends IntegrationTest {

    private static final String COE_SRM = "2e85e83b-f07c-11f1-83a0-0630e78fb6d3";
    private static final String COE_CHT = "2e85e267-f07c-11f1-83a0-0630e78fb6d3";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Clock clock;

    private final List<String> userIds = new ArrayList<>();
    private MockMvc mvc;
    private String tag;
    private LocalDate today;

    private String ceo;
    private String coo;
    private String cto;
    private String srmHead;
    private String chtHead;
    private String engLead;
    private String moduleLead;
    private String engineer;
    private String outsider;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        tag = UUID.randomUUID().toString().substring(0, 8);
        today = LocalDate.now(clock.withZone(AppConstants.ZONE_IST));

        ceo = user("Ceo", "CEO", null, null);
        coo = user("Coo", "COO", null, null);
        cto = user("Cto", "CTO", null, null);
        srmHead = user("SrmHead", "COE_HEAD", COE_SRM, null);
        chtHead = user("ChtHead", "COE_HEAD", COE_CHT, null);
        engLead = user("EngLead", "ENG_LEAD", COE_SRM, srmHead);
        moduleLead = user("ModuleLead", "MODULE_LEAD", COE_SRM, engLead);
        engineer = user("Engineer", "SE", COE_SRM, moduleLead);
        outsider = user("Outsider", "SE", COE_CHT, null);
    }

    @AfterEach
    void tearDown() {
        String in = "(" + String.join(",", Collections.nCopies(userIds.size(), "?")) + ")";
        Object[] ids = userIds.toArray();
        jdbc.update("DELETE FROM timesheet_entry WHERE user_id IN " + in, ids);
        jdbc.update("DELETE FROM timesheet_day WHERE user_id IN " + in, ids);
        jdbc.update("DELETE FROM task WHERE created_by IN " + in, ids);
        jdbc.update("DELETE FROM project_member WHERE project_id IN (SELECT id FROM project WHERE created_by IN " + in + ")", ids);
        jdbc.update("DELETE FROM project WHERE created_by IN " + in, ids);
        jdbc.update("UPDATE app_user SET manager_id = NULL WHERE id IN " + in, ids);
        jdbc.update("DELETE FROM app_user WHERE id IN " + in, ids);
    }

    @Test
    void createEditAndDelete_areStoredAndAudited() throws Exception {
        String id = createProject(srmHead, "Alpha", COE_SRM, engLead);

        as(srmHead, get("/api/v1/projects/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alpha " + tag))
                .andExpect(jsonPath("$.coeLabName").value("SRM CoE"))
                .andExpect(jsonPath("$.leadName").value("EngLead " + tag))
                .andExpect(jsonPath("$.createdBy").value(srmHead))
                .andExpect(jsonPath("$.team.length()").value(1))
                .andExpect(jsonPath("$.team[0].role").value("Project lead"))
                .andExpect(jsonPath("$.kpis.totalTasks").value(0))
                .andExpect(jsonPath("$.kpis.donePercent").value(0));

        as(srmHead, json(put("/api/v1/projects/" + id), updateJson(0, "Alpha 2", COE_SRM, moduleLead, "ACTIVE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.members[*].role", contains("Project lead", "Developer")))
                .andExpect(jsonPath("$.members[*].userId", contains(moduleLead, engLead)))
                .andExpect(jsonPath("$.members[0].lead").value(true));

        // Saved from a copy read before the last update
        as(srmHead, json(put("/api/v1/projects/" + id), updateJson(0, "Old copy", COE_SRM, moduleLead, "PLANNING")))
                .andExpect(status().isConflict());
        as(srmHead, get("/api/v1/projects/" + id))
                .andExpect(jsonPath("$.name").value("Alpha 2 " + tag))
                .andExpect(jsonPath("$.version").value(1));

        as(srmHead, delete("/api/v1/projects/" + id)).andExpect(status().isNoContent());
        as(srmHead, get("/api/v1/projects/" + id)).andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM project_member WHERE project_id = ?", Integer.class, id))
                .isZero();
        assertThat(jdbc.queryForList(
                "SELECT action FROM audit_log WHERE entity_type = 'project' AND entity_id = ? AND actor_id = ? ORDER BY id",
                String.class, id, srmHead)).containsExactlyInAnyOrder("CREATE", "UPDATE", "DELETE");
    }

    @Test
    void projectName_isUniqueIgnoringCase() throws Exception {
        createProject(ceo, "Alpha", null, engLead);

        as(ceo, json(post("/api/v1/projects"), projectJson("ALPHA", null, engLead, "PLANNING")))
                .andExpect(status().isConflict());
    }

    @Test
    void members_addEditRemove() throws Exception {
        String id = createProject(srmHead, "Alpha", COE_SRM, engLead);
        String members = "/api/v1/projects/" + id + "/members";

        as(srmHead, json(post(members), memberJson(engineer, "Developer", 20)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.designationCode").value("SE"))
                .andExpect(jsonPath("$.addedAt").isNotEmpty());
        as(srmHead, json(post(members), memberJson(engineer, "Developer", 20))).andExpect(status().isConflict());
        // Not in the lab head's scope (BLO-10)
        as(srmHead, json(post(members), memberJson(outsider, "Developer", 20))).andExpect(status().isNotFound());

        as(srmHead, json(put(members + "/" + engineer), "{\"role\":\"Tester\",\"plannedHoursWeek\":24}"))
                .andExpect(status().isOk());
        as(srmHead, get("/api/v1/projects/" + id))
                .andExpect(jsonPath("$.plannedHoursWeek").value(32))
                .andExpect(jsonPath("$.team[1].role").value("Tester"));

        as(srmHead, delete(members + "/" + engLead)).andExpect(status().isUnprocessableContent());

        String taskId = task(id, engineer, "TODO", today.plusDays(3), 4);
        as(srmHead, delete(members + "/" + engineer)).andExpect(status().isConflict());
        jdbc.update("UPDATE task SET status = 'DONE' WHERE id = ?", taskId);
        as(srmHead, delete(members + "/" + engineer)).andExpect(status().isNoContent());
        as(srmHead, delete(members + "/" + engineer)).andExpect(status().isNotFound());

        assertThat(jdbc.queryForList(
                "SELECT action FROM audit_log WHERE entity_type = 'project_member' AND entity_id = ? AND subject_user_id = ?",
                String.class, id + "/" + engineer, engineer)).containsExactlyInAnyOrder("CREATE", "UPDATE", "DELETE");
    }

    @Test
    void visibility_followsScope_andOutOfScopeIs404() throws Exception {
        String srm = createProject(ceo, "Srm", COE_SRM, moduleLead);
        String cht = createProject(ceo, "Cht", COE_CHT, outsider);
        String noLab = createProject(ceo, "NoLab", null, outsider);

        assertListed(ceo, srm, cht, noLab);
        assertListed(coo, srm, cht, noLab);
        assertListed(cto, srm, cht, noLab);
        assertListed(srmHead, srm);
        assertListed(chtHead, cht, noLab); // noLab through its lead
        assertListed(engLead, srm);
        assertListed(moduleLead, srm);
        assertListed(outsider, cht, noLab);
        as(engineer, get("/api/v1/projects").param("q", tag)).andExpect(jsonPath("$.content", empty()));

        as(srmHead, get("/api/v1/projects/" + srm)).andExpect(status().isOk());
        as(srmHead, get("/api/v1/projects/" + cht)).andExpect(status().isNotFound());
        as(engineer, get("/api/v1/projects/" + srm)).andExpect(status().isNotFound());
        as(srmHead, json(put("/api/v1/projects/" + cht), updateJson(0, "X", COE_CHT, outsider, "ACTIVE")))
                .andExpect(status().isNotFound());
        as(srmHead, delete("/api/v1/projects/" + cht)).andExpect(status().isNotFound());

        // US-03: another lab sees the project once one of its people is a member
        as(ceo, json(post("/api/v1/projects/" + cht + "/members"), memberJson(engineer, "Developer", 8)))
                .andExpect(status().isCreated());
        assertListed(srmHead, srm, cht);
        assertListed(engineer, cht);
        as(srmHead, delete("/api/v1/projects/" + cht)).andExpect(status().isForbidden());
    }

    @Test
    void onlyManagersOfTheLabCanChangeProjects() throws Exception {
        as(engLead, json(post("/api/v1/projects"), projectJson("Own", COE_SRM, engineer, "PLANNING")))
                .andExpect(status().isCreated());
        as(srmHead, json(post("/api/v1/projects"), projectJson("Other", COE_CHT, engLead, "PLANNING")))
                .andExpect(status().isForbidden());
        as(moduleLead, json(post("/api/v1/projects"), projectJson("Mine", COE_SRM, moduleLead, "PLANNING")))
                .andExpect(status().isForbidden());
        as(cto, json(post("/api/v1/projects"), projectJson("Any", COE_CHT, outsider, "PLANNING")))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/projects")).andExpect(status().isUnauthorized());
    }

    @Test
    void list_filtersSearchesAndSorts() throws Exception {
        String alpha = createProject(ceo, "Alpha", COE_SRM, engLead);
        String beta = createProject(ceo, "Beta", COE_CHT, outsider);
        jdbc.update("UPDATE project SET status = 'ACTIVE' WHERE id = ?", beta);

        assertIds(get("/api/v1/projects").param("q", tag).param("sort", "name,desc"), beta, alpha);
        assertIds(get("/api/v1/projects").param("q", tag).param("status", "ACTIVE"), beta);
        assertIds(get("/api/v1/projects").param("q", tag).param("coeLabId", COE_SRM), alpha);
        assertIds(get("/api/v1/projects").param("q", "englead " + tag), alpha); // lead or member name
        as(ceo, get("/api/v1/projects").param("sort", "nope")).andExpect(status().isBadRequest());
    }

    @Test
    void kpisAndTeamHours() throws Exception {
        String id = createProject(ceo, "Alpha", COE_SRM, engLead);
        as(ceo, json(post("/api/v1/projects/" + id + "/members"), memberJson(engineer, "Developer", 20)))
                .andExpect(status().isCreated());

        String done = task(id, engineer, "DONE", today.minusDays(5), 4);
        String inProgress = task(id, engineer, "IN_PROGRESS", today.minusDays(1), 8); // overdue
        task(id, engineer, "IN_REVIEW", today.plusDays(2), 2);
        task(id, null, "TODO", today, 6); // due today is not overdue
        task(id, engineer, "BLOCKED", today.plusDays(2), 5);

        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        String lastWeek = day(engineer, monday.minusDays(3));
        String thisWeek = day(engineer, monday);
        entry(lastWeek, engineer, monday.minusDays(3), id, done, 60);
        entry(thisWeek, engineer, monday, id, inProgress, 120);
        entry(thisWeek, engineer, monday, id, inProgress, 30); // second entry must not count the task twice
        entry(thisWeek, engineer, monday, id, null, 90); // project time without a task

        as(ceo, get("/api/v1/projects/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis.totalTasks").value(5))
                .andExpect(jsonPath("$.kpis.doneTasks").value(1))
                .andExpect(jsonPath("$.kpis.donePercent").value(20))
                .andExpect(jsonPath("$.kpis.inProgress").value(2))
                .andExpect(jsonPath("$.kpis.inReview").value(1))
                .andExpect(jsonPath("$.kpis.pending").value(1))
                .andExpect(jsonPath("$.kpis.unassigned").value(1))
                .andExpect(jsonPath("$.kpis.overdue").value(1))
                .andExpect(jsonPath("$.kpis.blocked").value(1))
                .andExpect(jsonPath("$.kpis.loggedHours").value(3.5))
                .andExpect(jsonPath("$.kpis.estimateHours").value(25.0))
                .andExpect(jsonPath("$.weekStart").value(monday.toString()))
                .andExpect(jsonPath("$.team[1].userId").value(engineer))
                .andExpect(jsonPath("$.team[1].loggedHoursThisWeek").value(4.0))
                .andExpect(jsonPath("$.team[1].openTasks").value(3));
    }

    @Test
    void delete_isBlockedByTasksAndByLoggedHours() throws Exception {
        String withTask = createProject(ceo, "WithTask", COE_SRM, engLead);
        task(withTask, null, "DONE", today, 4);
        String withHours = createProject(ceo, "WithHours", COE_SRM, engLead);
        entry(day(engineer, today), engineer, today, withHours, null, 60);

        as(ceo, delete("/api/v1/projects/" + withTask)).andExpect(status().isConflict());
        as(ceo, delete("/api/v1/projects/" + withHours)).andExpect(status().isConflict());
    }

    // ---- helpers ----

    private ResultActions as(String userId, MockHttpServletRequestBuilder request) throws Exception {
        String role = jdbc.queryForObject("SELECT designation_code FROM app_user WHERE id = ?", String.class, userId);
        MeResponse me = new MeResponse(userId, role, role + "@example.test",
                new MeResponse.DesignationSummary(role, role, (short) 0, false),
                new MeResponse.ScopeSummary("", "", null, null), "overview");
        // Set per request: a context set on the thread would leak into the next caller's request.
        return mvc.perform(request.with(authentication(new UsernamePasswordAuthenticationToken(
                me, "token", List.of(new SimpleGrantedAuthority("ROLE_" + role))))));
    }

    private void assertListed(String userId, String... projectIds) throws Exception {
        as(userId, get("/api/v1/projects").param("q", tag))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", containsInAnyOrder(projectIds)));
    }

    private void assertIds(MockHttpServletRequestBuilder request, String... projectIds) throws Exception {
        as(ceo, request).andExpect(status().isOk()).andExpect(jsonPath("$.content[*].id", contains(projectIds)));
    }

    private String createProject(String caller, String name, String coeLabId, String leadId) throws Exception {
        String body = as(caller, json(post("/api/v1/projects"), projectJson(name, coeLabId, leadId, "PLANNING")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String projectJson(String name, String coeLabId, String leadId, String status) {
        return """
                {"name":"%s %s","coeLabId":%s,"leadId":"%s","status":"%s","startDate":"2026-12-01","endDate":"2027-03-31"}
                """.formatted(name, tag, coeLabId == null ? "null" : "\"" + coeLabId + "\"", leadId, status);
    }

    private String updateJson(int version, String name, String coeLabId, String leadId, String status) {
        return projectJson(name, coeLabId, leadId, status).replace("{", "{\"version\":" + version + ",");
    }

    private static String memberJson(String userId, String role, int hours) {
        return "{\"userId\":\"%s\",\"role\":\"%s\",\"plannedHoursWeek\":%d}".formatted(userId, role, hours);
    }

    private String user(String name, String designation, String coeLabId, String managerId) {
        String id = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO app_user (id, email, full_name, designation_code, coe_lab_id, manager_id)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, name.toLowerCase() + "-" + tag + "@example.test", name + " " + tag, designation, coeLabId, managerId);
        userIds.add(id);
        return id;
    }

    private String task(String projectId, String assigneeId, String status, LocalDate due, int estimate) {
        String id = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO task (id, project_id, title, assignee_id, status, due_date, estimate_hours, created_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, projectId, "Task", assigneeId, status, due, estimate, ceo);
        return id;
    }

    private String day(String userId, LocalDate date) {
        String id = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO timesheet_day (id, user_id, work_date) VALUES (?, ?, ?)", id, userId, date);
        return id;
    }

    private void entry(String dayId, String userId, LocalDate date, String projectId, String taskId, int minutes) {
        jdbc.update("""
                INSERT INTO timesheet_entry
                    (id, timesheet_day_id, user_id, work_date, activity_type, project_id, task_id, minutes, description)
                VALUES (?, ?, ?, ?, 'PROJECT_WORK', ?, ?, ?, 'Work')
                """, UUID.randomUUID().toString(), dayId, userId, date, projectId, taskId, minutes);
    }
}
