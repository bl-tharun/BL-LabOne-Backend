package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.dto.response.reports.EngineerWorkloadResponse;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse.AppliedFilters;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse.CoeCellCount;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse.CoeLabCount;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse.DesignationMatrixRow;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse.DesignationMatrixTotals;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse.LocationCount;
import com.bridgelabz.labone.dto.response.reports.ExecutiveKpiResponse;
import com.bridgelabz.labone.dto.response.reports.HeadcountEmployeeItemResponse;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.GlobalExceptionHandler;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.security.SecurityConfig;
import com.bridgelabz.labone.service.AppUserService;
import com.bridgelabz.labone.service.ExecutiveReportService;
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
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.core.TypeInformation;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(
        classes = {
                ExecutiveReportController.class,
                GlobalExceptionHandler.class,
                SecurityConfig.class,
                ExecutiveReportControllerTest.TestBeans.class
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
@EnableSpringDataWebSupport(pageSerializationMode = EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO)
class ExecutiveReportControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ExecutiveReportService executiveReportService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(executiveReportService);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mvc.perform(get("/api/v1/reports/executive/headcount"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mvc.perform(get("/api/v1/reports/executive/headcount/employees"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/v1/reports/executive/kpis"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/v1/reports/executive/workload"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "SE")
    void nonExecutiveEngineerReceives403OnAllExecutiveEndpoints() throws Exception {
        mvc.perform(get("/api/v1/reports/executive/headcount"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mvc.perform(get("/api/v1/reports/executive/headcount/employees"))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/reports/executive/kpis"))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/reports/executive/workload"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "COE_HEAD")
    void coeHeadReceives403OnAllExecutiveEndpoints() throws Exception {
        mvc.perform(get("/api/v1/reports/executive/headcount"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/reports/executive/headcount/employees"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/reports/executive/kpis"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/reports/executive/workload"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CEO")
    void headcountReturns200WithCardsLocationsAndMatrix() throws Exception {
        ExecutiveHeadcountResponse payload = new ExecutiveHeadcountResponse(
                10L,
                List.of(new CoeLabCount("coe-1", "SRM-COE", "SRM CoE", "SRM-COE", "Chennai", 6L)),
                4L,
                List.of(
                        new LocationCount(null, "ALL", "All locations", 10L, true),
                        new LocationCount("loc-1", "SRM-COE", "Chennai", 6L, false),
                        new LocationCount(null, "NONE", "No location", 2L, false)
                ),
                List.of(new DesignationMatrixRow(
                        "SE", "Software Engineer", (short) 20,
                        List.of(new CoeCellCount("SRM-COE", "SRM CoE", 6L)), 4L, 10L)),
                new DesignationMatrixTotals(List.of(new CoeCellCount("SRM-COE", "SRM CoE", 6L)), 4L, 10L),
                new AppliedFilters("SRM-COE", null, null)
        );
        when(executiveReportService.getHeadcount("SRM-COE", null, null)).thenReturn(payload);

        mvc.perform(get("/api/v1/reports/executive/headcount").param("locationCode", "SRM-COE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeesOverall").value(10))
                .andExpect(jsonPath("$.coeLabCounts[0].coeCode").value("SRM-COE"))
                .andExpect(jsonPath("$.outsideCoesCount").value(4))
                .andExpect(jsonPath("$.locationCounts[0].allLocations").value(true))
                .andExpect(jsonPath("$.locationCounts[2].locationCode").value("NONE"))
                .andExpect(jsonPath("$.designationMatrix[0].designationCode").value("SE"))
                .andExpect(jsonPath("$.columnTotals.overallTotal").value(10));
    }

    @Test
    @WithMockUser(roles = "COO")
    void cooCanAccessAllFourExecutiveEndpoints() throws Exception {
        when(executiveReportService.getHeadcount(null, null, null)).thenReturn(new ExecutiveHeadcountResponse(
                0L, List.of(), 0L, List.of(), List.of(),
                new DesignationMatrixTotals(List.of(), 0L, 0L), new AppliedFilters(null, null, null)));
        mvc.perform(get("/api/v1/reports/executive/headcount"))
                .andExpect(status().isOk());

        HeadcountEmployeeItemResponse emp = new HeadcountEmployeeItemResponse(
                "u-1", "Neha", "neha@example.test", "SE", "Software Engineer",
                null, null, null, null, null, 40, "ACTIVE");
        when(executiveReportService.getHeadcountEmployees(
                eq("SE"), eq(null), eq(true), eq(null), eq("neha"), any()))
                .thenReturn(new PageImpl<>(List.of(emp), PageRequest.of(0, 10), 1));

        mvc.perform(get("/api/v1/reports/executive/headcount/employees")
                        .param("designationCode", "SE")
                        .param("outsideCoe", "true")
                        .param("q", "neha")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].fullName").value("Neha"))
                .andExpect(jsonPath("$.content[0].locationName").doesNotExist())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.page.size").value(10));

        ExecutiveKpiResponse kpis = new ExecutiveKpiResponse(
                0.0, 0L, 0L, 0L, 0L, 0L,
                new ExecutiveKpiResponse.DailyLogCompletion(0L, 0L, 0.0, LocalDate.of(2026, 12, 10)),
                LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10),
                List.of("batches", "students", "batchesNeedingAttention"));
        when(executiveReportService.getKpis(null, null, null, null)).thenReturn(kpis);
        mvc.perform(get("/api/v1/reports/executive/kpis"))
                .andExpect(status().isOk());

        when(executiveReportService.getEngineerWorkload(any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 25), 0));
        mvc.perform(get("/api/v1/reports/executive/workload"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "CTO")
    void kpisAndOutOfScopeDrilldownBehaveCorrectlyForCto() throws Exception {
        ExecutiveKpiResponse kpis = new ExecutiveKpiResponse(
                75.5, 1L, 3L, 8L, 2L, 3L,
                new ExecutiveKpiResponse.DailyLogCompletion(6L, 8L, 75.0, LocalDate.of(2026, 12, 10)),
                LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10),
                List.of("batches", "students", "batchesNeedingAttention")
        );
        when(executiveReportService.getKpis(
                LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 10), null, "SRM-COE"))
                .thenReturn(kpis);

        mvc.perform(get("/api/v1/reports/executive/kpis")
                        .param("fromDate", "2026-12-07")
                        .param("toDate", "2026-12-10")
                        .param("coeCode", "SRM-COE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageUtilisationPercent").value(75.5))
                .andExpect(jsonPath("$.openTasks").value(8))
                .andExpect(jsonPath("$.overdueTasks").value(2))
                .andExpect(jsonPath("$.activeProjects").value(3))
                .andExpect(jsonPath("$.dailyLogCompletion.completionPercent").value(75.0))
                .andExpect(jsonPath("$.unsupportedMetrics[0]").value("batches"));

        when(executiveReportService.getHeadcountEmployees(eq("CEO"), any(), any(), any(), any(), any()))
                .thenThrow(new ResourceNotFoundException("Designation", "CEO"));
        mvc.perform(get("/api/v1/reports/executive/headcount/employees").param("designationCode", "CEO"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @WithMockUser(roles = "CEO")
    void workloadReturns200WithPagination() throws Exception {
        EngineerWorkloadResponse row = new EngineerWorkloadResponse(
                "u-1", "Kiran", "kiran@example.test", "SSE", "Senior Software Engineer",
                "Bangalore", null, 40, 24, 36.0, 90.0, 4.0, 1L, 2L, 5L, false, true);
        when(executiveReportService.getEngineerWorkload(any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(row), PageRequest.of(0, 25), 1));

        mvc.perform(get("/api/v1/reports/executive/workload"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].actualHours").value(36.0))
                .andExpect(jsonPath("$.content[0].classHours").value(4.0))
                .andExpect(jsonPath("$.content[0].activeProjectsCount").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    @WithMockUser(roles = "CEO")
    void invalidSortDateOrFilterParamsReturn400And422And404() throws Exception {
        mvc.perform(get("/api/v1/reports/executive/kpis").param("fromDate", "not-a-date"))
                .andExpect(status().isBadRequest());

        when(executiveReportService.getHeadcountEmployees(any(), any(), any(), any(), any(), any()))
                .thenThrow(new PropertyReferenceException(
                        "badCol", TypeInformation.of(HeadcountEmployeeItemResponse.class), List.of()));
        mvc.perform(get("/api/v1/reports/executive/headcount/employees").param("sort", "badCol,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Cannot sort by 'badCol'"));

        when(executiveReportService.getKpis(any(), any(), any(), any()))
                .thenThrow(new BusinessRuleException("fromDate must not be after toDate"));
        mvc.perform(get("/api/v1/reports/executive/kpis")
                        .param("fromDate", "2026-12-10")
                        .param("toDate", "2026-12-01"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));

        when(executiveReportService.getHeadcount("MISSING", null, null))
                .thenThrow(new ResourceNotFoundException("Location", "MISSING"));
        mvc.perform(get("/api/v1/reports/executive/headcount").param("locationCode", "MISSING"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @TestConfiguration
    static class TestBeans {
        @Bean
        ExecutiveReportService executiveReportService() {
            return mock(ExecutiveReportService.class);
        }

        @Bean
        AppUserService appUserService() {
            return mock(AppUserService.class);
        }
    }
}
