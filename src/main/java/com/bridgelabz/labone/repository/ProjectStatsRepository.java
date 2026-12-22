package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.dto.response.ProjectKpiResponse;

import java.time.LocalDate;
import java.util.Map;

/**
 * Figures read from the task and timesheet tables for a project: KPIs, team activity and in-use checks (PRJ-03).
 */
public interface ProjectStatsRepository {

    /** @param today the current date in IST; an open task due before it is overdue */
    ProjectKpiResponse findKpis(String projectId, LocalDate today);

    /** Minutes logged on the project per user between two dates, inclusive, whatever the day's approval status. */
    Map<String, Integer> findLoggedMinutesByUser(String projectId, LocalDate from, LocalDate to);

    Map<String, Integer> findOpenTaskCountsByUser(String projectId);

    boolean hasTasks(String projectId);

    boolean hasTimesheetEntries(String projectId);

    int countOpenTasks(String projectId, String userId);
}
