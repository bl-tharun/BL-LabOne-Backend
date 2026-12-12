package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.response.reports.EngineerWorkloadResponse;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse;
import com.bridgelabz.labone.dto.response.reports.ExecutiveKpiResponse;
import com.bridgelabz.labone.dto.response.reports.HeadcountEmployeeItemResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

/**
 * Service for Executive Reports (CEO, COO, CTO) dashboard.
 */
public interface ExecutiveReportService {

    ExecutiveHeadcountResponse getHeadcount(String locationCode, String coeCode, Boolean outsideCoe);

    Page<HeadcountEmployeeItemResponse> getHeadcountEmployees(
            String designationCode,
            String coeCode,
            Boolean outsideCoe,
            String locationCode,
            String q,
            Pageable pageable);

    ExecutiveKpiResponse getKpis(LocalDate fromDate, LocalDate toDate, String locationCode, String coeCode);

    Page<EngineerWorkloadResponse> getEngineerWorkload(
            LocalDate fromDate,
            LocalDate toDate,
            String locationCode,
            String coeCode,
            String q,
            Pageable pageable);
}
