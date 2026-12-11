package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.dto.response.reports.EngineerWorkloadResponse;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse;
import com.bridgelabz.labone.dto.response.reports.ExecutiveKpiResponse;
import com.bridgelabz.labone.dto.response.reports.HeadcountEmployeeItemResponse;
import com.bridgelabz.labone.service.ExecutiveReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Phase 1 Executive Reports dashboard endpoints (CEO, COO, CTO).
 * Future dashboards (Approvals for COE_HEAD/APH/ENG_LEAD and My-Day for MODULE_LEAD/SSE/SE/ASE)
 * will live in sibling controllers under /api/v1/reports/.
 */
@Tag(name = "Executive Reports", description = "Executive headcount, KPI, and workload reports (CEO, COO, CTO)")
@RestController
@RequestMapping("/api/v1/reports/executive")
@PreAuthorize("hasAnyRole('CEO', 'COO', 'CTO')")
public class ExecutiveReportController {

    private final ExecutiveReportService executiveReportService;

    public ExecutiveReportController(ExecutiveReportService executiveReportService) {
        this.executiveReportService = executiveReportService;
    }

    @Operation(summary = "Get executive headcount cards, location pills, and Designation x CoE matrix")
    @GetMapping("/headcount")
    public ExecutiveHeadcountResponse getHeadcount(
            @RequestParam(required = false) String locationCode,
            @RequestParam(required = false) String coeCode,
            @RequestParam(required = false) Boolean outsideCoe) {
        return executiveReportService.getHeadcount(locationCode, coeCode, outsideCoe);
    }

    @Operation(summary = "Drill down into active employees behind a headcount card, location pill, or matrix cell")
    @GetMapping("/headcount/employees")
    public PagedModel<HeadcountEmployeeItemResponse> getHeadcountEmployees(
            @RequestParam(required = false) String designationCode,
            @RequestParam(required = false) String coeCode,
            @RequestParam(required = false) Boolean outsideCoe,
            @RequestParam(required = false) String locationCode,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @Min(0) Integer page,
            @RequestParam(required = false) @Min(1) @Max(100) Integer size,
            @ParameterObject Pageable pageable) {
        return new PagedModel<>(executiveReportService.getHeadcountEmployees(
                designationCode, coeCode, outsideCoe, locationCode, q, pageable));
    }

    @Operation(summary = "Get executive KPIs (utilisation, open/overdue tasks, active projects, daily log completion)")
    @GetMapping("/kpis")
    public ExecutiveKpiResponse getKpis(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String locationCode,
            @RequestParam(required = false) String coeCode) {
        return executiveReportService.getKpis(fromDate, toDate, locationCode, coeCode);
    }

    @Operation(summary = "Get paginated workload by engineer")
    @GetMapping("/workload")
    public PagedModel<EngineerWorkloadResponse> getEngineerWorkload(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String locationCode,
            @RequestParam(required = false) String coeCode,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @Min(0) Integer page,
            @RequestParam(required = false) @Min(1) @Max(100) Integer size,
            @ParameterObject Pageable pageable) {
        return new PagedModel<>(executiveReportService.getEngineerWorkload(
                fromDate, toDate, locationCode, coeCode, q, pageable));
    }
}
