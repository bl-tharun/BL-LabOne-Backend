package com.bridgelabz.labone.dashboard.laboverview;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Read-only query repository for the CoE Lab Head ({@code lab-overview}) dashboard.
 */
public interface CoeHeadDashboardRepository {

    Optional<CoeLabHeader> findCoeLabById(String coeLabId);

    Optional<String> findCoeLabIdByHeadUserId(String headUserId);

    List<ScopedEngineerRow> findScopedEngineersInCoeLab(String coeLabId);

    Map<String, ProjectAllocation> findNonCompletedProjectAllocationsByUserIds(List<String> userIds);

    Map<String, Long> findOpenTaskCountsByUserIds(List<String> userIds);

    TaskSummary findLabTaskSummary(String coeLabId, List<String> scopedEngineerIds, LocalDate todayIst);

    long countDailyLogsClosed(List<String> scopedEngineerIds, LocalDate workDate);

    record CoeLabHeader(
            String coeLabId,
            String coeLabCode,
            String coeLabName,
            String locationName
    ) {
    }

    record ScopedEngineerRow(
            String userId,
            String fullName,
            String designationCode,
            String designationName,
            String locationName,
            int capacityHours
    ) {
    }

    record ProjectAllocation(
            int plannedHoursWeek,
            long projectsCount
    ) {
        static final ProjectAllocation EMPTY = new ProjectAllocation(0, 0L);
    }

    record TaskSummary(
            long openTasksCount,
            long overdueTasksCount
    ) {
        static final TaskSummary EMPTY = new TaskSummary(0L, 0L);
    }
}
