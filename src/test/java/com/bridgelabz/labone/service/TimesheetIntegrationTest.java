package com.bridgelabz.labone.service;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.constant.AppConstants;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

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

    private MockMvc mvc;
    private String seId;
    private String ceoId;
    private LocalDate workDate;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        seId = UUID.randomUUID().toString();
        ceoId = UUID.randomUUID().toString();
        LocalDate todayIst = LocalDate.now(clock.withZone(AppConstants.ZONE_IST));
        workDate = todayIst.getDayOfWeek() == DayOfWeek.SUNDAY ? todayIst.minusDays(1) : todayIst;

        jdbc.update("""
                INSERT INTO app_user (id, email, full_name, designation_code, capacity_hours, status)
                VALUES (?, ?, 'SE Timesheet', 'SE', 40, 'ACTIVE')
                """, seId, "se.ts." + seId + "@example.test");
        jdbc.update("""
                INSERT INTO app_user (id, email, full_name, designation_code, capacity_hours, status)
                VALUES (?, ?, 'CEO User', 'CEO', 40, 'ACTIVE')
                """, ceoId, "ceo.ts." + ceoId + "@example.test");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        jdbc.update("DELETE FROM audit_log WHERE subject_user_id IN (?, ?)", seId, ceoId);
        jdbc.update("DELETE FROM timesheet_entry WHERE user_id IN (?, ?)", seId, ceoId);
        jdbc.update("DELETE FROM timesheet_day WHERE user_id IN (?, ?)", seId, ceoId);
        jdbc.update("DELETE FROM app_user WHERE id IN (?, ?)", seId, ceoId);
    }

    @Test
    void fullLifecycleCreateUpdateDeleteSubmitAndLocking() throws Exception {
        authenticateAs(seId, "SE", true);

        String createResp = mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"MEETING\",\"minutes\":120,\"description\":\"Sprint planning\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.minutes").value(120))
                .andReturn().getResponse().getContentAsString();

        String entryId = createResp.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");

        mvc.perform(put("/api/v1/timesheet-entries/" + entryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"MEETING\",\"minutes\":180,\"description\":\"Updated planning\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minutes").value(180));

        mvc.perform(get("/api/v1/timesheets/me").param("week", workDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalWeekMinutes").value(180));

        mvc.perform(post("/api/v1/timesheets/me/" + workDate + "/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockers\":\"None\",\"nextPlan\":\"Code review\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        mvc.perform(delete("/api/v1/timesheet-entries/" + entryId))
                .andExpect(status().isConflict());
    }

    @Test
    void nonLoggingCeoGets403() throws Exception {
        authenticateAs(ceoId, "CEO", false);

        mvc.perform(get("/api/v1/timesheets/me"))
                .andExpect(status().isForbidden());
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
