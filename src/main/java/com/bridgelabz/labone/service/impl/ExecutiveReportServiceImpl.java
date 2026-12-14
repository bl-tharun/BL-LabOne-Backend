package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.response.ScopeContext;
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
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.ExecutiveReportRepository;
import com.bridgelabz.labone.repository.ExecutiveReportRepository.CoeCountRow;
import com.bridgelabz.labone.repository.ExecutiveReportRepository.DesignationRef;
import com.bridgelabz.labone.repository.ExecutiveReportRepository.LocationCountRow;
import com.bridgelabz.labone.repository.ExecutiveReportRepository.MatrixCellRow;
import com.bridgelabz.labone.repository.ExecutiveReportRepository.TaskKpiSummary;
import com.bridgelabz.labone.repository.ExecutiveReportRepository.WorkloadKpiSummary;
import com.bridgelabz.labone.service.ExecutiveReportService;
import com.bridgelabz.labone.service.ScopeService;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.core.TypeInformation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Enforces executive role/scope authorization, validates filters, and builds headcount/KPI/workload reports.
 */
@Service
@Transactional(readOnly = true)
public class ExecutiveReportServiceImpl implements ExecutiveReportService {

    private static final Set<String> EXECUTIVE_ROLES = Set.of(
            AppConstants.ROLE_CEO,
            AppConstants.ROLE_COO,
            AppConstants.ROLE_CTO
    );
    private static final String PERMISSION_VIEW_REPORTS = "VIEW_REPORTS";
    private static final int WORKING_DAYS_PER_WEEK = 6;
    private static final int MAX_RANGE_DAYS = 93;
    private static final LocalTime DAILY_CUTOFF_IST = LocalTime.of(19, 30);
    private static final Set<String> ALLOWED_EMPLOYEE_SORTS = Set.of(
            "fullName", "email", "designationCode", "rank", "capacityHours", "locationName", "coeLabName"
    );
    private static final Set<String> ALLOWED_WORKLOAD_SORTS = Set.of(
            "fullName", "designationCode", "rank", "capacityHours",
            "plannedHoursWeek", "actualHours", "utilisationPercent",
            "activeProjectsCount", "openTasksCount"
    );
    private static final List<String> UNSUPPORTED_METRICS = List.of(
            "batches", "students", "batchesNeedingAttention"
    );

    private final ExecutiveReportRepository repository;
    private final ScopeService scopeService;
    private final Clock clock;

    public ExecutiveReportServiceImpl(
            ExecutiveReportRepository repository,
            ScopeService scopeService,
            Clock clock) {
        this.repository = repository;
        this.scopeService = scopeService;
        this.clock = clock;
    }

    @Override
    public ExecutiveHeadcountResponse getHeadcount(String locationCode, String coeCode, Boolean outsideCoe) {
        ScopeContext scope = requireExecutiveScope();
        String normLocation = normalizeLocationFilter(locationCode);
        String normCoe = normalizeCoeFilter(coeCode);
        validateConflictingCoeFilter(normCoe, outsideCoe);

        List<CoeLabCount> allCoeLabs = repository.findAllCoeLabsOrdered();
        List<LocationCount> allLocations = repository.findAllLocationsOrdered();
        List<DesignationRef> allDesignations = repository.findAllDesignationsOrdered();

        List<CoeCountRow> coeCounts = repository.countActiveUsersByCoeLab(
                scope.orgWide(), scope.visibleUserIds(), normLocation, normCoe, outsideCoe);
        Map<String, Long> coeCountMap = new HashMap<>();
        long outsideCoesCount = 0L;
        long employeesOverall = 0L;
        for (CoeCountRow row : coeCounts) {
            employeesOverall += row.count();
            if (row.coeCode() == null) {
                outsideCoesCount += row.count();
            } else {
                coeCountMap.put(row.coeCode(), row.count());
            }
        }

        List<CoeLabCount> coeLabCards = allCoeLabs.stream()
                .map(c -> new CoeLabCount(
                        c.coeLabId(), c.coeCode(), c.coeName(),
                        c.locationCode(), c.locationName(),
                        coeCountMap.getOrDefault(c.coeCode(), 0L)))
                .toList();

        List<LocationCountRow> locCounts = repository.countActiveUsersByLocation(
                scope.orgWide(), scope.visibleUserIds(), normCoe, outsideCoe);
        Map<String, Long> locCountMap = new HashMap<>();
        long noLocationCount = 0L;
        long totalAcrossLocations = 0L;
        for (LocationCountRow row : locCounts) {
            totalAcrossLocations += row.count();
            if (row.locationCode() == null) {
                noLocationCount += row.count();
            } else {
                locCountMap.put(row.locationCode(), row.count());
            }
        }

        List<LocationCount> locationPills = new ArrayList<>();
        locationPills.add(new LocationCount(
                null, AppConstants.ALL_LOCATIONS_CODE, "All locations", totalAcrossLocations, true));
        for (LocationCount loc : allLocations) {
            locationPills.add(new LocationCount(
                    loc.locationId(), loc.locationCode(), loc.locationName(),
                    locCountMap.getOrDefault(loc.locationCode(), 0L), false));
        }
        locationPills.add(new LocationCount(
                null, AppConstants.NO_LOCATION_CODE, "No location", noLocationCount, false));

        List<MatrixCellRow> matrixRows = repository.countDesignationCoeMatrix(
                scope.orgWide(), scope.visibleUserIds(), normLocation, normCoe, outsideCoe);
        Map<String, Map<String, Long>> matrixMap = new HashMap<>();
        Map<String, Long> outsideByDesignation = new HashMap<>();
        for (MatrixCellRow cell : matrixRows) {
            if (cell.coeCode() == null) {
                outsideByDesignation.merge(cell.designationCode(), cell.count(), Long::sum);
            } else {
                matrixMap.computeIfAbsent(cell.designationCode(), k -> new HashMap<>())
                        .merge(cell.coeCode(), cell.count(), Long::sum);
            }
        }

        Map<String, Long> colTotalsMap = new HashMap<>();
        long totalOutside = 0L;
        long grandTotal = 0L;

        List<DesignationMatrixRow> designationMatrix = new ArrayList<>();
        for (DesignationRef desig : allDesignations) {
            Map<String, Long> rowCoeMap = matrixMap.getOrDefault(desig.code(), Map.of());
            List<CoeCellCount> rowCells = new ArrayList<>();
            long rowSum = 0L;
            for (CoeLabCount coe : allCoeLabs) {
                long cellCount = rowCoeMap.getOrDefault(coe.coeCode(), 0L);
                rowCells.add(new CoeCellCount(coe.coeCode(), coe.coeName(), cellCount));
                rowSum += cellCount;
                colTotalsMap.merge(coe.coeCode(), cellCount, Long::sum);
            }
            long rowOutside = outsideByDesignation.getOrDefault(desig.code(), 0L);
            rowSum += rowOutside;
            totalOutside += rowOutside;
            grandTotal += rowSum;

            designationMatrix.add(new DesignationMatrixRow(
                    desig.code(), desig.name(), desig.rank(), rowCells, rowOutside, rowSum));
        }

        List<CoeCellCount> totalCells = allCoeLabs.stream()
                .map(c -> new CoeCellCount(c.coeCode(), c.coeName(), colTotalsMap.getOrDefault(c.coeCode(), 0L)))
                .toList();

        return new ExecutiveHeadcountResponse(
                employeesOverall,
                coeLabCards,
                outsideCoesCount,
                locationPills,
                designationMatrix,
                new DesignationMatrixTotals(totalCells, totalOutside, grandTotal),
                new AppliedFilters(normLocation, normCoe, outsideCoe)
        );
    }

    @Override
    public Page<HeadcountEmployeeItemResponse> getHeadcountEmployees(
            String designationCode,
            String coeCode,
            Boolean outsideCoe,
            String locationCode,
            String q,
            Pageable pageable) {
        ScopeContext scope = requireExecutiveScope();
        validateSort(pageable.getSort(), ALLOWED_EMPLOYEE_SORTS, HeadcountEmployeeItemResponse.class);

        String normLocation = normalizeLocationFilter(locationCode);
        String normCoe = normalizeCoeFilter(coeCode);
        validateConflictingCoeFilter(normCoe, outsideCoe);
        String normDesignation = normalizeAndCheckDesignation(scope, designationCode);

        return repository.findHeadcountEmployees(
                scope.orgWide(), scope.visibleUserIds(),
                normDesignation, normCoe, outsideCoe, normLocation, q, pageable);
    }

    @Override
    public ExecutiveKpiResponse getKpis(LocalDate fromDate, LocalDate toDate, String locationCode, String coeCode) {
        ScopeContext scope = requireExecutiveScope();
        String normLocation = normalizeLocationFilter(locationCode);
        String normCoe = normalizeCoeFilter(coeCode);

        ZonedDateTime nowIst = ZonedDateTime.now(clock.withZone(AppConstants.ZONE_IST));
        LocalDate today = nowIst.toLocalDate();
        LocalDate effectiveTo = toDate != null ? toDate : today;
        LocalDate effectiveFrom = fromDate != null
                ? fromDate
                : effectiveTo.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new BusinessRuleException("fromDate must not be after toDate");
        }

        int workingDays = countWorkingDays(effectiveFrom, effectiveTo);
        LocalDate logCompletionDate = resolveLastCutoffWorkingDay(nowIst);

        WorkloadKpiSummary workload = repository.findWorkloadSummaryForKpis(
                scope.orgWide(), scope.visibleUserIds(), effectiveFrom, effectiveTo, workingDays, normLocation, normCoe);
        TaskKpiSummary tasks = repository.findTaskSummaryForKpis(
                scope.orgWide(), scope.visibleUserIds(), today, normLocation, normCoe);
        long activeProjects = repository.countActiveProjects(
                scope.orgWide(), scope.visibleUserIds(), normLocation, normCoe);
        ExecutiveKpiResponse.DailyLogCompletion dailyLog = repository.findDailyLogCompletion(
                scope.orgWide(), scope.visibleUserIds(), logCompletionDate, normLocation, normCoe);

        double scaledTotalCapacityMinutes = (workload.totalCapacityHours() * 60.0 * workingDays) / WORKING_DAYS_PER_WEEK;
        double avgUtil = scaledTotalCapacityMinutes > 0.0
                ? Math.round(((workload.totalActualMinutes() * 100.0) / scaledTotalCapacityMinutes) * 100.0) / 100.0
                : 0.0;

        return new ExecutiveKpiResponse(
                avgUtil,
                workload.overCapacityEngineers(),
                workload.underCapacityEngineers(),
                tasks.openTasks(),
                tasks.overdueTasks(),
                activeProjects,
                dailyLog,
                effectiveFrom,
                effectiveTo,
                today,
                UNSUPPORTED_METRICS
        );
    }

    @Override
    public Page<EngineerWorkloadResponse> getEngineerWorkload(
            LocalDate fromDate,
            LocalDate toDate,
            String locationCode,
            String coeCode,
            String q,
            Pageable pageable) {
        ScopeContext scope = requireExecutiveScope();
        validateSort(pageable.getSort(), ALLOWED_WORKLOAD_SORTS, EngineerWorkloadResponse.class);

        String normLocation = normalizeLocationFilter(locationCode);
        String normCoe = normalizeCoeFilter(coeCode);

        LocalDate today = LocalDate.now(clock.withZone(AppConstants.ZONE_IST));
        LocalDate effectiveTo = toDate != null ? toDate : today;
        LocalDate effectiveFrom = fromDate != null
                ? fromDate
                : effectiveTo.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new BusinessRuleException("fromDate must not be after toDate");
        }

        int workingDays = countWorkingDays(effectiveFrom, effectiveTo);

        return repository.findEngineerWorkload(
                scope.orgWide(), scope.visibleUserIds(),
                effectiveFrom, effectiveTo, workingDays, normLocation, normCoe, q, pageable);
    }

    private ScopeContext requireExecutiveScope() {
        ScopeContext scope = scopeService.currentScope();
        if (scope == null
                || !EXECUTIVE_ROLES.contains(scope.designationCode())
                || !scopeService.hasPermission(scope, PERMISSION_VIEW_REPORTS)) {
            throw new AccessDeniedException("Executive reports require CEO, COO, or CTO role");
        }
        return scope;
    }

    private String normalizeLocationFilter(String locationCode) {
        if (locationCode == null || locationCode.isBlank()) {
            return null;
        }
        String normalized = locationCode.strip().toUpperCase(Locale.ROOT);
        if (!AppConstants.ALL_LOCATIONS_CODE.equals(normalized)
                && !AppConstants.NO_LOCATION_CODE.equals(normalized)
                && !repository.existsLocationByCode(normalized)) {
            throw new ResourceNotFoundException("Location", locationCode);
        }
        return normalized;
    }

    private String normalizeCoeFilter(String coeCode) {
        if (coeCode == null || coeCode.isBlank()) {
            return null;
        }
        String normalized = coeCode.strip().toUpperCase(Locale.ROOT);
        if (!repository.existsCoeLabByCode(normalized)) {
            throw new ResourceNotFoundException("CoeLab", coeCode);
        }
        return normalized;
    }

    private static void validateConflictingCoeFilter(String coeCode, Boolean outsideCoe) {
        if (Boolean.TRUE.equals(outsideCoe) && coeCode != null) {
            throw new BusinessRuleException("Cannot combine outsideCoe=true with coeCode");
        }
    }

    private String normalizeAndCheckDesignation(ScopeContext scope, String designationCode) {
        if (designationCode == null || designationCode.isBlank()) {
            return null;
        }
        String normalized = designationCode.strip().toUpperCase(Locale.ROOT);
        short targetRank = repository.findDesignationRankByCode(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Designation", designationCode));
        if (!scope.orgWide() && targetRank > scope.rank()) {
            throw new ResourceNotFoundException("Designation", designationCode);
        }
        return normalized;
    }

    private static int countWorkingDays(LocalDate fromDate, LocalDate toDate) {
        // Bounds the loop below and the timesheet aggregate the range drives.
        if (ChronoUnit.DAYS.between(fromDate, toDate) >= MAX_RANGE_DAYS) {
            throw new BusinessRuleException("Date range must be at most " + MAX_RANGE_DAYS + " days");
        }
        int count = 0;
        for (LocalDate d = fromDate; !d.isAfter(toDate); d = d.plusDays(1)) {
            if (d.getDayOfWeek() != DayOfWeek.SUNDAY) {
                count++;
            }
        }
        return count;
    }

    private static LocalDate resolveLastCutoffWorkingDay(ZonedDateTime nowIst) {
        LocalDate date = nowIst.toLocalDate();
        if (date.getDayOfWeek() != DayOfWeek.SUNDAY && !nowIst.toLocalTime().isBefore(DAILY_CUTOFF_IST)) {
            return date;
        }
        LocalDate prev = date.minusDays(1);
        while (prev.getDayOfWeek() == DayOfWeek.SUNDAY) {
            prev = prev.minusDays(1);
        }
        return prev;
    }

    private static void validateSort(Sort sort, Set<String> allowedProperties, Class<?> targetClass) {
        if (sort == null || sort.isUnsorted()) {
            return;
        }
        for (Sort.Order order : sort) {
            if (!allowedProperties.contains(order.getProperty())) {
                throw new PropertyReferenceException(order.getProperty(), TypeInformation.of(targetClass), List.of());
            }
        }
    }
}
