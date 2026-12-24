package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.dto.response.reports.EngineerWorkloadResponse;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse;
import com.bridgelabz.labone.dto.response.reports.ExecutiveKpiResponse;
import com.bridgelabz.labone.dto.response.reports.HeadcountEmployeeItemResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Portable (MySQL + PostgreSQL) read-only queries for Executive Reports (CEO, COO, CTO).
 */
public interface ExecutiveReportRepository {

    boolean existsLocationByCode(String code);

    boolean existsCoeLabByCode(String code);

    Optional<Short> findDesignationRankByCode(String code);

    List<ExecutiveHeadcountResponse.CoeLabCount> findAllCoeLabsOrdered();

    List<ExecutiveHeadcountResponse.LocationCount> findAllLocationsOrdered();

    List<DesignationRef> findAllDesignationsOrdered();

    List<CoeCountRow> countActiveUsersByCoeLab(
            boolean orgWide,
            Set<String> visibleUserIds,
            String locationCode,
            String coeCode,
            Boolean outsideCoe);

    List<LocationCountRow> countActiveUsersByLocation(
            boolean orgWide,
            Set<String> visibleUserIds,
            String coeCode,
            Boolean outsideCoe);

    List<MatrixCellRow> countDesignationCoeMatrix(
            boolean orgWide,
            Set<String> visibleUserIds,
            String locationCode,
            String coeCode,
            Boolean outsideCoe);

    Page<HeadcountEmployeeItemResponse> findHeadcountEmployees(
            boolean orgWide,
            Set<String> visibleUserIds,
            String designationCode,
            String coeCode,
            Boolean outsideCoe,
            String locationCode,
            String q,
            Pageable pageable);

    WorkloadKpiSummary findWorkloadSummaryForKpis(
            boolean orgWide,
            Set<String> visibleUserIds,
            LocalDate fromDate,
            LocalDate toDate,
            int workingDays,
            String locationCode,
            String coeCode);

    TaskKpiSummary findTaskSummaryForKpis(
            boolean orgWide,
            Set<String> visibleUserIds,
            LocalDate asOfDate,
            String locationCode,
            String coeCode);

    long countActiveProjects(
            boolean orgWide,
            Set<String> visibleUserIds,
            String locationCode,
            String coeCode);

    ExecutiveKpiResponse.DailyLogCompletion findDailyLogCompletion(
            boolean orgWide,
            Set<String> visibleUserIds,
            LocalDate asOfDate,
            String locationCode,
            String coeCode);

    Page<EngineerWorkloadResponse> findEngineerWorkload(
            boolean orgWide,
            Set<String> visibleUserIds,
            LocalDate fromDate,
            LocalDate toDate,
            int workingDays,
            String locationCode,
            String coeCode,
            String q,
            Pageable pageable);

    record DesignationRef(String code, String name, short rank) {
    }

    record CoeCountRow(String coeCode, long count) {
    }

    record LocationCountRow(String locationCode, long count) {
    }

    record MatrixCellRow(String designationCode, String coeCode, long count) {
    }

    record WorkloadKpiSummary(
            long totalCapacityHours,
            long totalActualMinutes,
            long overCapacityEngineers,
            long underCapacityEngineers
    ) {
    }

    record TaskKpiSummary(long openTasks, long overdueTasks) {
    }
}
