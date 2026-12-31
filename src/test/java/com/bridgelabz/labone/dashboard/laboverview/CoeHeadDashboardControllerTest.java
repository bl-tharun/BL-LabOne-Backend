package com.bridgelabz.labone.dashboard.laboverview;

import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardResponse.EngineerWorkloadRow;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardResponse.PlannedHoursWeek;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.GlobalExceptionHandler;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.security.SecurityConfig;
import com.bridgelabz.labone.service.AppUserService;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(
        classes = {
                CoeHeadDashboardController.class,
                GlobalExceptionHandler.class,
                SecurityConfig.class,
                CoeHeadDashboardControllerTest.TestBeans.class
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
class CoeHeadDashboardControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private CoeHeadDashboardService dashboardService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(dashboardService);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void unauthenticatedRequestReturns401() throws Exception {
        mvc.perform(get("/api/v1/dashboards/coe-head"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @WithMockUser(roles = "SE")
    void seEngineerReceives403() throws Exception {
        mvc.perform(get("/api/v1/dashboards/coe-head"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @WithMockUser(roles = "ASE")
    void aseEngineerReceives403() throws Exception {
        mvc.perform(get("/api/v1/dashboards/coe-head"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "MODULE_LEAD")
    void moduleLeadReceives403() throws Exception {
        mvc.perform(get("/api/v1/dashboards/coe-head"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ENG_LEAD")
    void engLeadReceives403() throws Exception {
        mvc.perform(get("/api/v1/dashboards/coe-head"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "COE_HEAD")
    void coeHeadReceives200WithKpisAndWorkloadTable() throws Exception {
        CoeHeadDashboardResponse payload = samplePayload();
        when(dashboardService.getDashboard(null, null)).thenReturn(payload);

        mvc.perform(get("/api/v1/dashboards/coe-head"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coeLabCode").value("SRM-COE"))
                .andExpect(jsonPath("$.averageUtilisationPercent").value(70.0))
                .andExpect(jsonPath("$.overCapacityCount").value(1))
                .andExpect(jsonPath("$.under50Count").value(1))
                .andExpect(jsonPath("$.openTasksCount").value(10))
                .andExpect(jsonPath("$.overdueTasksCount").value(2))
                .andExpect(jsonPath("$.batchesCount").value(0))
                .andExpect(jsonPath("$.studentsCount").value(0))
                .andExpect(jsonPath("$.batchesNeedingAttentionCount").value(0))
                .andExpect(jsonPath("$.dailyLogsClosedCount").value(2))
                .andExpect(jsonPath("$.dailyLogsTotalEngineers").value(3))
                .andExpect(jsonPath("$.dailyLogsDate").value("2026-11-28"))
                .andExpect(jsonPath("$.dailyLogsDateLabel").value("Sat 28 Nov"))
                .andExpect(jsonPath("$.batchDataAvailable").value(false))
                .andExpect(jsonPath("$.workloadByEngineer[0].fullName").value("Asha"))
                .andExpect(jsonPath("$.workloadByEngineer[0].plannedHoursWeek.projectsHours").value(48))
                .andExpect(jsonPath("$.workloadByEngineer[0].plannedHoursWeek.utilisationPercent").value(120))
                .andExpect(jsonPath("$.workloadByEngineer[0].flag").value("OVER_CAPACITY"));
    }

    @Test
    @WithMockUser(roles = "APH")
    void aphReceives200() throws Exception {
        when(dashboardService.getDashboard(null, null)).thenReturn(samplePayload());

        mvc.perform(get("/api/v1/dashboards/coe-head"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coeLabId").value("coe-srm"));
    }

    @Test
    @WithMockUser(roles = "ASST_PRACTICE_HEAD")
    void asstPracticeHeadReceives200() throws Exception {
        when(dashboardService.getDashboard(null, null)).thenReturn(samplePayload());

        mvc.perform(get("/api/v1/dashboards/coe-head"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coeLabId").value("coe-srm"));
    }

    @Test
    @WithMockUser(roles = "CEO")
    void ceoCanPassDateAndCoeLabIdAndGets200() throws Exception {
        LocalDate date = LocalDate.of(2026, 11, 28);
        when(dashboardService.getDashboard(date, "coe-srm")).thenReturn(samplePayload());

        mvc.perform(get("/api/v1/dashboards/coe-head")
                        .param("date", "2026-11-28")
                        .param("coeLabId", "coe-srm"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coeLabCode").value("SRM-COE"));
    }

    @Test
    @WithMockUser(roles = "COE_HEAD")
    void outOfScopeCoeLabIdReturns404() throws Exception {
        when(dashboardService.getDashboard(null, "coe-gla"))
                .thenThrow(new ResourceNotFoundException("CoeLab", "coe-gla"));

        mvc.perform(get("/api/v1/dashboards/coe-head").param("coeLabId", "coe-gla"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @WithMockUser(roles = "COE_HEAD")
    void sundayDateReturns422AndMalformedDateReturns400() throws Exception {
        when(dashboardService.getDashboard(LocalDate.of(2026, 11, 29), null))
                .thenThrow(new BusinessRuleException("Date must be a working day (Monday to Saturday); Sundays are excluded"));

        mvc.perform(get("/api/v1/dashboards/coe-head").param("date", "2026-11-29"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));

        mvc.perform(get("/api/v1/dashboards/coe-head").param("date", "invalid-date"))
                .andExpect(status().isBadRequest());
    }

    private static CoeHeadDashboardResponse samplePayload() {
        return new CoeHeadDashboardResponse(
                "coe-srm",
                "SRM-COE",
                "SRM CoE",
                "Chennai",
                LocalDate.of(2026, 11, 28),
                70.0,
                1L,
                1L,
                10L,
                2L,
                0L,
                0L,
                0L,
                2L,
                3L,
                LocalDate.of(2026, 11, 28),
                "Sat 28 Nov",
                false,
                "Batch, student, timetable class, and responsibility tables are planned for a later release",
                List.of(new EngineerWorkloadRow(
                        "eng-1",
                        "Asha",
                        "MODULE_LEAD",
                        "Module Lead",
                        "Chennai",
                        new PlannedHoursWeek(0, 48, 0, 48, 40, 120),
                        0L,
                        3L,
                        5L,
                        "OVER_CAPACITY"
                ))
        );
    }

    @TestConfiguration
    static class TestBeans {
        @Bean
        CoeHeadDashboardService coeHeadDashboardService() {
            return mock(CoeHeadDashboardService.class);
        }

        @Bean
        AppUserService appUserService() {
            return mock(AppUserService.class);
        }
    }
}
