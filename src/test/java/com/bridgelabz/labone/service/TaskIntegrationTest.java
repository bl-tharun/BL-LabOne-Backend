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
import com.bridgelabz.labone.repository.SkillRepository;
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

/** Tasks API on real TiDB (BLO-26, BLO-27): scope by role, filters, status history, assignment and candidates. */
class TaskIntegrationTest extends IntegrationTest {

    private static final String COE_SRM = "2e85e83b-f07c-11f1-83a0-0630e78fb6d3";
    private static final String COE_CHT = "2e85e267-f07c-11f1-83a0-0630e78fb6d3";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Clock clock;
    @Autowired private SkillRepository skillRepository;

    private final List<String> userIds = new ArrayList<>();
    private MockMvc mvc;
    private String tag;
    private LocalDate today;

    private String ceo;
    private String cto;
    private String srmHead;
    private String chtHead;
    private String engLead;
    private String moduleLead;
    private String engineer;
    private String colleague;
    private String outsider;
    private String project;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        tag = UUID.randomUUID().toString().substring(0, 8);
        today = LocalDate.now(clock.withZone(AppConstants.ZONE_IST));

        ceo = user("Ceo", "CEO", null, null);
        cto = user("Cto", "CTO", null, null);
        srmHead = user("SrmHead", "COE_HEAD", COE_SRM, null);
        chtHead = user("ChtHead", "COE_HEAD", COE_CHT, null);
        engLead = user("EngLead", "ENG_LEAD", COE_SRM, srmHead);
        moduleLead = user("ModuleLead", "MODULE_LEAD", COE_SRM, engLead);
        engineer = user("Engineer", "SE", COE_SRM, moduleLead);
        colleague = user("Colleague", "SE", COE_SRM, engLead);
        outsider = user("Outsider", "SE", COE_CHT, chtHead);
        project = project("Alpha", COE_SRM, engLead);
        member(project, engineer);
        member(project, colleague);
    }

    @AfterEach
    void tearDown() {
        String in = "(" + String.join(",", Collections.nCopies(userIds.size(), "?")) + ")";
        Object[] ids = userIds.toArray();
        String tasks = "(SELECT id FROM task WHERE created_by IN " + in + ")";
        jdbc.update("DELETE FROM timesheet_entry WHERE user_id IN " + in, ids);
        jdbc.update("DELETE FROM timesheet_day WHERE user_id IN " + in, ids);
        jdbc.update("DELETE FROM task_status_history WHERE task_id IN " + tasks, ids);
        jdbc.update("DELETE FROM task_skill WHERE task_id IN " + tasks, ids);
        jdbc.update("DELETE FROM task WHERE created_by IN " + in, ids);
        jdbc.update("DELETE FROM user_skill WHERE user_id IN " + in, ids);
        jdbc.update("DELETE FROM skill WHERE name LIKE ?", "%" + tag);
        jdbc.update("DELETE FROM project_member WHERE project_id IN (SELECT id FROM project WHERE created_by IN " + in + ")", ids);
        jdbc.update("DELETE FROM project WHERE created_by IN " + in, ids);
        jdbc.update("UPDATE app_user SET manager_id = NULL WHERE id IN " + in, ids);
        jdbc.update("DELETE FROM app_user WHERE id IN " + in, ids);
    }

    @Test
    void createEditAndDelete_areStoredAndAudited() throws Exception {
        skill("Java " + tag);
        skill("React " + tag);

        String body = as(engLead, json(post("/api/v1/projects/" + project + "/tasks"), """
                {"title":"Login %s","description":"Sign-in page","skills":["java %s","React %s"],"estimateHours":6.5,
                 "priority":"HIGH","startDate":"%s","dueDate":"%s"}
                """.formatted(tag, tag, tag, today, today.plusDays(3))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.projectName").value("Alpha " + tag))
                .andExpect(jsonPath("$.version").value(0))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");

        // A change to the skills alone must raise the version too
        as(engLead, json(put("/api/v1/tasks/" + id), updateJson(0, "Login " + tag, "[\"React " + tag + "\"]")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));
        as(engLead, get("/api/v1/tasks/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.task.skills", contains("React " + tag)))
                .andExpect(jsonPath("$.task.estimateHours").value(6.5))
                .andExpect(jsonPath("$.task.priority").value("HIGH"))
                .andExpect(jsonPath("$.task.version").value(1))
                .andExpect(jsonPath("$.history.length()").value(1))
                .andExpect(jsonPath("$.history[0].changedByName").value("EngLead " + tag))
                .andExpect(jsonPath("$.history[0].changedAt").isNotEmpty());
        as(engLead, json(put("/api/v1/tasks/" + id), updateJson(0, "Old copy", "[]")))
                .andExpect(status().isConflict());

        as(engLead, delete("/api/v1/tasks/" + id)).andExpect(status().isNoContent());
        as(engLead, get("/api/v1/tasks/" + id)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM task_skill WHERE task_id = ?", Integer.class, id)).isZero();
        assertThat(jdbc.queryForList(
                "SELECT action FROM audit_log WHERE entity_type = 'task' AND entity_id = ? AND actor_id = ?",
                String.class, id, engLead)).containsExactlyInAnyOrder("CREATE", "UPDATE", "DELETE");
    }

    @Test
    void visibility_byRole_andOutOfScopeIs404() throws Exception {
        String other = project("Beta", COE_CHT, chtHead);
        member(other, outsider);
        String mine = task(project, engineer, "TODO", today, "MEDIUM");
        String theirs = task(project, colleague, "TODO", today, "MEDIUM");
        String backlog = task(project, null, "TODO", today, "MEDIUM");
        String cht = task(other, outsider, "TODO", today, "MEDIUM");

        assertListed(ceo, mine, theirs, backlog, cht);
        assertListed(cto, mine, theirs, backlog, cht);
        assertListed(srmHead, mine, theirs, backlog);
        assertListed(chtHead, cht);
        assertListed(engLead, mine, theirs, backlog);
        assertListed(moduleLead, mine, theirs, backlog); // through the engineer on their team
        assertListed(engineer, mine);
        assertListed(outsider, cht);

        // A member sees the whole project from the project page
        as(engineer, get("/api/v1/projects/" + project + "/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", containsInAnyOrder(mine, theirs, backlog)));
        as(engineer, get("/api/v1/tasks/" + theirs)).andExpect(status().isOk());

        for (String caller : List.of(chtHead, outsider)) {
            as(caller, get("/api/v1/tasks/" + mine)).andExpect(status().isNotFound());
            as(caller, get("/api/v1/projects/" + project + "/tasks")).andExpect(status().isNotFound());
            as(caller, delete("/api/v1/tasks/" + mine)).andExpect(status().isNotFound());
            as(caller, json(put("/api/v1/tasks/" + mine), updateJson(0, "Nope", "[]")))
                    .andExpect(status().isNotFound());
            as(caller, json(post("/api/v1/tasks/" + mine + "/status"), "{\"status\":\"IN_PROGRESS\"}"))
                    .andExpect(status().isNotFound());
            as(caller, json(post("/api/v1/projects/" + project + "/tasks"), createJson()))
                    .andExpect(status().isNotFound());
        }
        mvc.perform(get("/api/v1/tasks")).andExpect(status().isUnauthorized());
    }

    @Test
    void whoMayAddTasksAndChangeStatus() throws Exception {
        String create = "/api/v1/projects/" + project + "/tasks";
        as(engineer, json(post(create), createJson())).andExpect(status().isForbidden());
        as(moduleLead, json(post(create), createJson())).andExpect(status().isForbidden()); // neither lead nor member
        member(project, moduleLead);
        as(moduleLead, json(post(create), createJson())).andExpect(status().isCreated());

        String mine = task(project, engineer, "TODO", today, "MEDIUM");
        String theirs = task(project, colleague, "TODO", today, "MEDIUM");
        String start = "{\"status\":\"IN_PROGRESS\"}";
        as(engineer, json(post("/api/v1/tasks/" + theirs + "/status"), start)).andExpect(status().isForbidden());
        as(moduleLead, json(post("/api/v1/tasks/" + theirs + "/status"), start)).andExpect(status().isForbidden());
        as(engineer, json(post("/api/v1/tasks/" + mine + "/status"), start)).andExpect(status().isOk());
        as(engLead, json(post("/api/v1/tasks/" + theirs + "/status"), start)).andExpect(status().isOk());
    }

    @Test
    void filtersSearchAndSort() throws Exception {
        String overdue = task(project, engineer, "IN_PROGRESS", today.minusDays(1), "LOW");
        String dueToday = task(project, colleague, "TODO", today, "MEDIUM");
        String done = task(project, engineer, "DONE", today.minusDays(5), "MEDIUM");
        String backlog = task(project, null, "TODO", today.plusDays(1), "HIGH");

        assertIds(tasks(), done, overdue, dueToday, backlog); // by due date
        assertIds(tasks().param("overdue", "true"), overdue);
        assertIds(tasks().param("unassigned", "true"), backlog);
        assertIds(tasks().param("status", "TODO"), dueToday, backlog);
        assertIds(tasks().param("assigneeId", engineer), done, overdue);
        assertIds(tasks().param("projectId", project).param("status", "DONE"), done);
        assertIds(get("/api/v1/tasks").param("q", "colleague " + tag), dueToday); // assignee name
        assertIds(tasks().param("sort", "priority,desc").param("size", "1"), backlog);
        assertIds(tasks().param("sort", "priority,asc").param("size", "1"), overdue);
        as(ceo, get("/api/v1/tasks").param("sort", "skills")).andExpect(status().isBadRequest());
        as(ceo, tasks().param("status", "BLOCKED")).andExpect(jsonPath("$.content", empty()));
    }

    @Test
    void status_keepsHistory_includingTheTimesheetsChange() throws Exception {
        String id = task(project, engineer, "TODO", today, "MEDIUM");
        String url = "/api/v1/tasks/" + id + "/status";

        as(engineer, json(post(url), "{\"status\":\"BLOCKED\"}")).andExpect(status().isUnprocessableContent());
        as(engineer, json(post(url), "{\"status\":\"BLOCKED\",\"reason\":\"No access\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blockedReason").value("No access"));

        // Logging time as In progress unblocks the task (TS-04). Monday, because Sundays can't be logged.
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        as(engineer, json(post("/api/v1/timesheets/me/" + monday + "/entries"), """
                {"activityType":"PROJECT_WORK","projectId":"%s","taskId":"%s","minutes":90,
                 "workStatus":"IN_PROGRESS","description":"Got access"}
                """.formatted(project, id))).andExpect(status().isCreated());
        as(engineer, json(post(url), "{\"status\":\"IN_REVIEW\"}")).andExpect(status().isOk());
        as(engineer, json(post(url), "{\"status\":\"DONE\"}")).andExpect(status().isForbidden());
        as(engLead, json(post(url), "{\"status\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedOn").value(today.toString()));

        as(engLead, get("/api/v1/tasks/" + id))
                .andExpect(jsonPath("$.task.status").value("DONE"))
                .andExpect(jsonPath("$.task.blockedReason").isEmpty())
                .andExpect(jsonPath("$.task.loggedHours").value(1.5))
                .andExpect(jsonPath("$.history[*].toStatus", containsInAnyOrder("BLOCKED", "IN_PROGRESS", "IN_REVIEW", "DONE")))
                .andExpect(jsonPath("$.history[*].source", containsInAnyOrder("MANUAL", "TIMESHEET", "MANUAL", "MANUAL")));
        as(engLead, delete("/api/v1/tasks/" + id)).andExpect(status().isConflict()); // hours are logged on it
    }

    @Test
    void assign_reassign_andAutoAddTheMember() throws Exception {
        member(project, moduleLead);
        String newcomer = user("Newcomer", "ASE", COE_SRM, moduleLead);
        String id = task(project, null, "TODO", today, "LOW");
        String url = "/api/v1/tasks/" + id + "/assignment";

        as(engineer, json(post(url), assignJson(newcomer, 0))).andExpect(status().isForbidden());
        as(chtHead, json(post(url), assignJson(outsider, 0))).andExpect(status().isNotFound());
        as(moduleLead, json(post(url), assignJson(colleague, 0))).andExpect(status().isNotFound()); // not their team
        as(moduleLead, json(post(url), assignJson(moduleLead, 0))).andExpect(status().isUnprocessableContent());
        as(ceo, json(post(url), assignJson(cto, 0))).andExpect(status().isUnprocessableContent());

        as(moduleLead, json(post(url), assignJson(newcomer, 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeName").value("Newcomer " + tag))
                .andExpect(jsonPath("$.assignedByName").value("ModuleLead " + tag))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.version").value(1));
        assertThat(jdbc.queryForObject(
                "SELECT planned_hours_week FROM project_member WHERE project_id = ? AND user_id = ?",
                Integer.class, project, newcomer)).isEqualTo(4);

        as(moduleLead, json(post(url), assignJson(engineer, 0))).andExpect(status().isConflict());
        as(moduleLead, json(post(url), assignJson(engineer, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(engineer));
        as(engLead, json(post(url), assignJson(colleague, 2))).andExpect(status().isOk());
        as(moduleLead, json(post(url), assignJson(engineer, 3))).andExpect(status().isForbidden()); // colleague's task
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE action = 'ASSIGN' AND entity_id = ?", Integer.class, id)).isEqualTo(3);
    }

    @Test
    void candidates_areRankedBySkillsThenFreeHoursThenMembership() throws Exception {
        int java = skill("Java " + tag);
        int react = skill("React " + tag);
        String id = task(project, null, "TODO", today, "LOW");
        jdbc.update("INSERT INTO task_skill (task_id, skill_id) VALUES (?, ?), (?, ?)", id, java, id, react);
        // engineer and colleague are members at the default 8 hours; the project is ACTIVE
        String both = user("Both", "SE", COE_SRM, engLead);
        String expert = user("Expert", "SE", COE_SRM, engLead);
        String inactive = user("Inactive", "SE", COE_SRM, engLead);
        jdbc.update("UPDATE app_user SET status = 'INACTIVE' WHERE id = ?", inactive);
        userSkill(both, java, 1);
        userSkill(both, react, 1);
        userSkill(expert, java, 5);
        userSkill(colleague, java, 2);
        userSkill(inactive, java, 5);
        task(project, engineer, "IN_PROGRESS", today, "LOW");
        String url = "/api/v1/tasks/" + id + "/candidates";

        // The Module Lead has no skill match but is free; the engineer has 8 planned hours
        as(engLead, get(url))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].userId", contains(both, expert, colleague, moduleLead, engineer)))
                .andExpect(jsonPath("$.content[0].matchedSkills", contains("Java " + tag, "React " + tag)))
                .andExpect(jsonPath("$.content[2].freeHours").value(32))
                .andExpect(jsonPath("$.content[2].projectMember").value(true))
                .andExpect(jsonPath("$.content[3].freeHours").value(40))
                .andExpect(jsonPath("$.content[3].projectMember").value(false))
                .andExpect(jsonPath("$.content[4].openTasks").value(1));
        as(engLead, get(url).param("q", "expert " + tag).param("size", "1"))
                .andExpect(jsonPath("$.content[*].userId", contains(expert)))
                .andExpect(jsonPath("$.page.totalElements").value(1));
        as(ceo, get(url).param("q", "cto " + tag)).andExpect(jsonPath("$.content", empty()));
        as(engineer, get(url)).andExpect(status().isForbidden());
        as(outsider, get(url)).andExpect(status().isNotFound());
    }

    // ---- helpers ----

    private ResultActions as(String userId, MockHttpServletRequestBuilder request) throws Exception {
        String role = jdbc.queryForObject("SELECT designation_code FROM app_user WHERE id = ?", String.class, userId);
        MeResponse me = new MeResponse(userId, role, role + "@example.test",
                new MeResponse.DesignationSummary(role, role, (short) 0, false),
                new MeResponse.ScopeSummary("", "", null, null), "overview");
        return mvc.perform(request.with(authentication(new UsernamePasswordAuthenticationToken(
                me, "token", List.of(new SimpleGrantedAuthority("ROLE_" + role))))));
    }

    private MockHttpServletRequestBuilder tasks() {
        return get("/api/v1/tasks").param("q", "Task " + tag);
    }

    private void assertListed(String userId, String... taskIds) throws Exception {
        as(userId, tasks()).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", containsInAnyOrder(taskIds)));
    }

    private void assertIds(MockHttpServletRequestBuilder request, String... taskIds) throws Exception {
        as(ceo, request).andExpect(status().isOk()).andExpect(jsonPath("$.content[*].id", contains(taskIds)));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String createJson() {
        return "{\"title\":\"New %s\",\"dueDate\":\"%s\"}".formatted(tag, today);
    }

    private String updateJson(int version, String title, String skills) {
        return """
                {"version":%d,"title":"%s","description":"Sign-in page","skills":%s,"startDate":"%s","dueDate":"%s"}
                """.formatted(version, title, skills, today, today.plusDays(3));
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

    private String project(String name, String coeLabId, String leadId) {
        String id = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO project (id, name, coe_lab_id, lead_id, status, start_date, end_date, created_by)
                VALUES (?, ?, ?, ?, 'ACTIVE', '2026-12-01', '2027-03-31', ?)
                """, id, name + " " + tag, coeLabId, leadId, ceo);
        return id;
    }

    private void member(String projectId, String userId) {
        jdbc.update("INSERT INTO project_member (project_id, user_id) VALUES (?, ?)", projectId, userId);
    }

    private String task(String projectId, String assigneeId, String status, LocalDate due, String priority) {
        String id = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO task (id, project_id, title, assignee_id, status, due_date, priority, created_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, projectId, "Task " + tag, assigneeId, status, due, priority, ceo);
        return id;
    }

    private int skill(String name) {
        int id = skillRepository.nextId();
        jdbc.update("INSERT INTO skill (id, name) VALUES (?, ?)", id, name);
        return id;
    }

    private void userSkill(String userId, int skillId, int level) {
        jdbc.update("INSERT INTO user_skill (user_id, skill_id, level) VALUES (?, ?, ?)", userId, skillId, level);
    }

    private String assignJson(String assigneeId, int version) {
        return """
                {"assigneeId":"%s","startDate":"%s","dueDate":"%s","priority":"HIGH","version":%d}
                """.formatted(assigneeId, today, today.plusDays(2), version);
    }
}
