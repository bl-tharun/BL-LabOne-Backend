package com.bridgelabz.labone.dashboard.laboverview;

import com.bridgelabz.labone.constant.AppConstants;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * CoE Lab Head ({@code lab-overview}) dashboard endpoint serving KPI cards and engineer workload.
 */
@Tag(name = "CoE Lab Head Dashboard", description = "CoE Lab Head (lab-overview) KPI summary and engineer workload")
@RestController
@RequestMapping(AppConstants.API + "/dashboards/coe-head")
@PreAuthorize("hasAnyRole('CEO', 'COO', 'CTO', 'COE_HEAD', 'APH', 'ASST_PRACTICE_HEAD')")
public class CoeHeadDashboardController {

    private final CoeHeadDashboardService dashboardService;

    public CoeHeadDashboardController(CoeHeadDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @Operation(summary = "Get CoE Lab Head lab-overview KPI cards and workload by engineer")
    @GetMapping
    public CoeHeadDashboardResponse getDashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String coeLabId) {
        return dashboardService.getDashboard(date, coeLabId);
    }
}
