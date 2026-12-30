package com.bridgelabz.labone.dashboard.laboverview;

import java.time.LocalDate;
import java.util.List;

/**
 * Response payload for the CoE Lab Head ({@code lab-overview}) dashboard:
 * KPI summary cards and the workload-by-engineer table.
 */
public record CoeHeadDashboardResponse(
        String coeLabId,
        String coeLabCode,
        String coeLabName,
        String locationName,
        LocalDate date,
        double averageUtilisationPercent,
        long overCapacityCount,
        long under50Count,
        long openTasksCount,
        long overdueTasksCount,
        long batchesCount,
        long studentsCount,
        long batchesNeedingAttentionCount,
        long dailyLogsClosedCount,
        long dailyLogsTotalEngineers,
        LocalDate dailyLogsDate,
        String dailyLogsDateLabel,
        boolean batchDataAvailable,
        String batchDataNote,
        List<EngineerWorkloadRow> workloadByEngineer
) {

    public record EngineerWorkloadRow(
            String userId,
            String fullName,
            String designationCode,
            String designationName,
            String locationName,
            PlannedHoursWeek plannedHoursWeek,
            long batchesCount,
            long projectsCount,
            long openTasksCount,
            String flag
    ) {
    }

    public record PlannedHoursWeek(
            int classesHours,
            int projectsHours,
            int responsibilitiesHours,
            int totalPlannedHours,
            int capacityHours,
            int utilisationPercent
    ) {
    }
}
