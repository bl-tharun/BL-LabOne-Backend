package com.bridgelabz.labone.dashboard.laboverview;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardRepository.CoeLabHeader;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardRepository.ProjectAllocation;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardRepository.ScopedEngineerRow;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardRepository.TaskSummary;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardResponse.EngineerWorkloadRow;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardResponse.PlannedHoursWeek;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.service.ScopeService;
import com.bridgelabz.labone.util.WorkingDays;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Implements the CoE Lab Head ({@code lab-overview}) KPI summary and engineer workload table.
 * Enforces designation role checks, {@code AUTH-04} CoE lab scoping, and IST working-day rules.
 */
@Service
@Transactional(readOnly = true)
public class CoeHeadDashboardServiceImpl implements CoeHeadDashboardService {

    private static final String ROLE_APH = "APH";
    private static final String ROLE_ASST_PRACTICE_HEAD = "ASST_PRACTICE_HEAD";
    private static final String PERMISSION_VIEW_REPORTS = "VIEW_REPORTS";

    private static final Set<String> LEADERSHIP_ROLES = Set.of(
            AppConstants.ROLE_CEO,
            AppConstants.ROLE_COO,
            AppConstants.ROLE_CTO
    );
    private static final Set<String> ALLOWED_ROLES = Set.of(
            AppConstants.ROLE_CEO,
            AppConstants.ROLE_COO,
            AppConstants.ROLE_CTO,
            AppConstants.ROLE_COE_HEAD,
            ROLE_APH,
            ROLE_ASST_PRACTICE_HEAD
    );

    private static final String FLAG_OVER_CAPACITY = "OVER_CAPACITY";
    private static final String FLAG_UNDER_50 = "UNDER_50";
    private static final String FLAG_NORMAL = "NORMAL";
    private static final String BATCH_DATA_NOTE =
            "Batch, student, timetable class, and responsibility tables are planned for a later release";
    private static final DateTimeFormatter DAILY_LOG_DATE_LABEL_FORMATTER =
            DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    private final CoeHeadDashboardRepository repository;
    private final ScopeService scopeService;
    private final Clock clock;

    public CoeHeadDashboardServiceImpl(
            CoeHeadDashboardRepository repository,
            ScopeService scopeService,
            Clock clock) {
        this.repository = repository;
        this.scopeService = scopeService;
        this.clock = clock;
    }

    @Override
    public CoeHeadDashboardResponse getDashboard(LocalDate date, String coeLabId) {
        ScopeContext scope = requireAllowedScope();
        ZonedDateTime nowIst = ZonedDateTime.now(clock.withZone(AppConstants.ZONE_IST));
        LocalDate todayIst = nowIst.toLocalDate();
        LocalDate effectiveDate = resolveEffectiveDate(date, nowIst);

        String targetCoeLabId = resolveTargetCoeLabId(scope, coeLabId);
        CoeLabHeader coeLab = repository.findCoeLabById(targetCoeLabId)
                .orElseThrow(() -> new ResourceNotFoundException("CoeLab", targetCoeLabId));

        List<ScopedEngineerRow> engineers = repository.findScopedEngineersInCoeLab(coeLab.coeLabId());
        List<String> engineerIds = engineers.stream().map(ScopedEngineerRow::userId).toList();

        TaskSummary taskSummary = repository.findLabTaskSummary(coeLab.coeLabId(), engineerIds, todayIst);
        String dateLabel = effectiveDate.format(DAILY_LOG_DATE_LABEL_FORMATTER);

        if (engineers.isEmpty()) {
            return new CoeHeadDashboardResponse(
                    coeLab.coeLabId(),
                    coeLab.coeLabCode(),
                    coeLab.coeLabName(),
                    coeLab.locationName(),
                    effectiveDate,
                    0.0,
                    0L,
                    0L,
                    taskSummary.openTasksCount(),
                    taskSummary.overdueTasksCount(),
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    effectiveDate,
                    dateLabel,
                    false,
                    BATCH_DATA_NOTE,
                    List.of()
            );
        }

        Map<String, ProjectAllocation> projectAllocations =
                repository.findActiveProjectAllocationsByUserIds(engineerIds);
        Map<String, Long> openTaskCounts =
                repository.findOpenTaskCountsByUserIds(engineerIds);
        long dailyLogsClosedCount = repository.countDailyLogsClosed(engineerIds, effectiveDate);

        long overCapacityCount = 0L;
        long under50Count = 0L;
        long utilisationSum = 0L;
        List<EngineerWorkloadRow> workloadRows = new ArrayList<>(engineers.size());

        for (ScopedEngineerRow eng : engineers) {
            ProjectAllocation alloc = projectAllocations.getOrDefault(eng.userId(), ProjectAllocation.EMPTY);
            long engineerOpenTasks = openTaskCounts.getOrDefault(eng.userId(), 0L);

            int classesHours = 0;
            int projectsHours = alloc.plannedHoursWeek();
            int responsibilitiesHours = 0;
            int totalPlannedHours = classesHours + projectsHours + responsibilitiesHours;
            int capacityHours = eng.capacityHours();
            int utilisationPercent = capacityHours > 0
                    ? (int) Math.round((totalPlannedHours * 100.0) / capacityHours)
                    : 0;

            String flag;
            if (utilisationPercent > 100) {
                flag = FLAG_OVER_CAPACITY;
                overCapacityCount++;
            } else if (utilisationPercent < 50) {
                flag = FLAG_UNDER_50;
                under50Count++;
            } else {
                flag = FLAG_NORMAL;
            }

            utilisationSum += utilisationPercent;

            workloadRows.add(new EngineerWorkloadRow(
                    eng.userId(),
                    eng.fullName(),
                    eng.designationCode(),
                    eng.designationName(),
                    eng.locationName(),
                    new PlannedHoursWeek(
                            classesHours,
                            projectsHours,
                            responsibilitiesHours,
                            totalPlannedHours,
                            capacityHours,
                            utilisationPercent
                    ),
                    0L,
                    alloc.projectsCount(),
                    engineerOpenTasks,
                    flag
            ));
        }

        double averageUtilisationPercent =
                Math.round((utilisationSum * 100.0) / engineers.size()) / 100.0;

        return new CoeHeadDashboardResponse(
                coeLab.coeLabId(),
                coeLab.coeLabCode(),
                coeLab.coeLabName(),
                coeLab.locationName(),
                effectiveDate,
                averageUtilisationPercent,
                overCapacityCount,
                under50Count,
                taskSummary.openTasksCount(),
                taskSummary.overdueTasksCount(),
                0L,
                0L,
                0L,
                dailyLogsClosedCount,
                engineers.size(),
                effectiveDate,
                dateLabel,
                false,
                BATCH_DATA_NOTE,
                List.copyOf(workloadRows)
        );
    }

    private ScopeContext requireAllowedScope() {
        ScopeContext scope = scopeService.currentScope();
        if (scope == null
                || !ALLOWED_ROLES.contains(scope.designationCode())
                || !scopeService.hasPermission(scope, PERMISSION_VIEW_REPORTS)) {
            throw new AccessDeniedException("CoE Lab Head dashboard requires COE_HEAD, APH, or executive role");
        }
        return scope;
    }

    private static LocalDate resolveEffectiveDate(LocalDate requestedDate, ZonedDateTime nowIst) {
        if (requestedDate == null) {
            return WorkingDays.lastPastCutoff(nowIst);
        }
        if (requestedDate.getDayOfWeek() == DayOfWeek.SUNDAY) {
            throw new BusinessRuleException("Date must be a working day (Monday to Saturday); Sundays are excluded");
        }
        return requestedDate;
    }

    private String resolveTargetCoeLabId(ScopeContext scope, String requestedCoeLabId) {
        String normalizedRequested = (requestedCoeLabId != null && !requestedCoeLabId.isBlank())
                ? requestedCoeLabId.strip()
                : null;

        String callerCoeLabId = resolveCallerCoeLabId(scope);

        if (LEADERSHIP_ROLES.contains(scope.designationCode())) {
            String targetId = normalizedRequested != null ? normalizedRequested : callerCoeLabId;
            if (targetId == null) {
                throw new BusinessRuleException("coeLabId is required when signed-in user is not assigned to a CoE lab");
            }
            return targetId;
        }

        // COE_HEAD / APH may only view their own CoE lab; any other lab is masked as 404 (AUTH-04).
        if (normalizedRequested != null) {
            if (callerCoeLabId == null || !callerCoeLabId.equals(normalizedRequested)) {
                throw new ResourceNotFoundException("CoeLab", normalizedRequested);
            }
            return normalizedRequested;
        }

        if (callerCoeLabId == null) {
            throw new ResourceNotFoundException("CoeLab", "assigned");
        }
        return callerCoeLabId;
    }

    // The lab a head runs wins over the lab on their profile: setting a lab's head does not update the profile.
    private String resolveCallerCoeLabId(ScopeContext scope) {
        String profileLabId = (scope.coeLabId() != null && !scope.coeLabId().isBlank())
                ? scope.coeLabId().strip()
                : null;
        if (profileLabId != null && !AppConstants.ROLE_COE_HEAD.equals(scope.designationCode())) {
            return profileLabId;
        }
        return repository.findCoeLabIdByHeadUserId(scope.userId()).orElse(profileLabId);
    }
}
