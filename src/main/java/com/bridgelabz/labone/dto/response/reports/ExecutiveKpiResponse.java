package com.bridgelabz.labone.dto.response.reports;

import java.time.LocalDate;
import java.util.List;

/**
 * Executive KPI summary backed by app_user, designation, project, task, timesheet_day, and timesheet_entry.
 */
public record ExecutiveKpiResponse(
        double averageUtilisationPercent,
        long overCapacityEngineers,
        long underCapacityEngineers,
        long openTasks,
        long overdueTasks,
        long activeProjects,
        DailyLogCompletion dailyLogCompletion,
        LocalDate periodStart,
        LocalDate periodEnd,
        LocalDate asOfDate,
        List<String> unsupportedMetrics
) {

    public record DailyLogCompletion(
            long loggedCount,
            long expectedCount,
            double completionPercent,
            LocalDate date
    ) {
    }
}
