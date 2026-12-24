package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.dto.response.TimesheetDayResponse;
import com.bridgelabz.labone.dto.response.TimesheetEntryResponse;
import com.bridgelabz.labone.dto.response.TimesheetWeekResponse;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.GlobalExceptionHandler;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.security.SecurityConfig;
import com.bridgelabz.labone.service.AppUserService;
import com.bridgelabz.labone.service.TimesheetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(
        classes = {
                TimesheetController.class,
                GlobalExceptionHandler.class,
                SecurityConfig.class,
                TimesheetControllerTest.TestBeans.class
        },
        initializers = ConfigDataApplicationContextInitializer.class
)
@ImportAutoConfiguration({
        DispatcherServletAutoConfiguration.class,
        WebMvcAutoConfiguration.class,
        HttpMessageConvertersAutoConfiguration.class,
        JacksonAutoConfiguration.class,
        SecurityAutoConfiguration.class,
        ServletWebSecurityAutoConfiguration.class
})
class TimesheetControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private TimesheetService timesheetService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(timesheetService);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mvc.perform(get("/api/v1/timesheets/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mvc.perform(post("/api/v1/timesheets/me/2026-12-10/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"MEETING\",\"minutes\":60,\"description\":\"Sync\"}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(put("/api/v1/timesheet-entries/e-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"MEETING\",\"minutes\":60,\"description\":\"Sync\"}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(delete("/api/v1/timesheet-entries/e-1"))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/v1/timesheets/me/2026-12-10/submit"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "SE")
    void getMyWeekReturns200WithFlags() throws Exception {
        TimesheetDayResponse day = new TimesheetDayResponse(
                "d-1", "se-1", LocalDate.of(2026, 12, 10), "DRAFT", 360,
                true, false, null, null, null, null, null, null, null, List.of());
        TimesheetWeekResponse week = new TimesheetWeekResponse(
                LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 12), 420, 360, List.of(day));
        when(timesheetService.getMyWeek(LocalDate.of(2026, 12, 10))).thenReturn(week);

        mvc.perform(get("/api/v1/timesheets/me").param("week", "2026-12-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyTargetMinutes").value(420))
                .andExpect(jsonPath("$.totalWeekMinutes").value(360))
                .andExpect(jsonPath("$.days[0].belowTargetFlag").value(true))
                .andExpect(jsonPath("$.days[0].overTenHoursFlag").value(false));
    }

    @Test
    @WithMockUser(roles = "SE")
    void addUpdateDeleteAndSubmitEntriesReturnExpectedStatusAndJson() throws Exception {
        TimesheetEntryResponse entry = new TimesheetEntryResponse(
                "e-1", "d-1", LocalDate.of(2026, 12, 10), "MEETING",
                null, null, null, null, (short) 60, null, "Standup sync", false, Instant.now(), Instant.now());
        when(timesheetService.addEntry(eq(LocalDate.of(2026, 12, 10)), any())).thenReturn(entry);
        when(timesheetService.updateEntry(eq("e-1"), any())).thenReturn(entry);
        doNothing().when(timesheetService).deleteEntry("e-1");

        mvc.perform(post("/api/v1/timesheets/me/2026-12-10/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"MEETING\",\"minutes\":60,\"description\":\"Standup sync\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("e-1"))
                .andExpect(jsonPath("$.minutes").value(60));

        mvc.perform(put("/api/v1/timesheet-entries/e-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"MEETING\",\"minutes\":60,\"description\":\"Standup sync\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("e-1"));

        mvc.perform(delete("/api/v1/timesheet-entries/e-1"))
                .andExpect(status().isNoContent());

        TimesheetDayResponse submitted = new TimesheetDayResponse(
                "d-1", "se-1", LocalDate.of(2026, 12, 10), "SUBMITTED", 420,
                false, false, "None", "Next task", null, Instant.now(), null, null, null, List.of(entry));
        when(timesheetService.submitDay(eq(LocalDate.of(2026, 12, 10)), any())).thenReturn(submitted);

        mvc.perform(post("/api/v1/timesheets/me/2026-12-10/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockers\":\"None\",\"nextPlan\":\"Next task\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.blockers").value("None"));
    }

    @Test
    @WithMockUser(roles = "SE")
    void errorResponsesFollowRfc9457ProblemJson() throws Exception {
        mvc.perform(post("/api/v1/timesheets/me/2026-12-10/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"\",\"minutes\":15,\"description\":\"hi\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors").isArray());

        when(timesheetService.addEntry(any(), any()))
                .thenThrow(new BusinessRuleException("Sundays are not working days"));
        mvc.perform(post("/api/v1/timesheets/me/2026-12-06/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"MEETING\",\"minutes\":60,\"description\":\"Standup\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));

        when(timesheetService.updateEntry(eq("other-id"), any()))
                .thenThrow(new ResourceNotFoundException("TimesheetEntry", "other-id"));
        mvc.perform(put("/api/v1/timesheet-entries/other-id")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityType\":\"MEETING\",\"minutes\":60,\"description\":\"Standup\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        doThrow(new ConflictException("Timesheet day is SUBMITTED and cannot be modified"))
                .when(timesheetService).deleteEntry("locked-id");
        mvc.perform(delete("/api/v1/timesheet-entries/locked-id"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        when(timesheetService.getMyWeek(any()))
                .thenThrow(new AccessDeniedException("Only time-logging designations can manage timesheets"));
        mvc.perform(get("/api/v1/timesheets/me"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @TestConfiguration
    static class TestBeans {
        @Bean
        TimesheetService timesheetService() {
            return mock(TimesheetService.class);
        }

        @Bean
        AppUserService appUserService() {
            return mock(AppUserService.class);
        }
    }
}
