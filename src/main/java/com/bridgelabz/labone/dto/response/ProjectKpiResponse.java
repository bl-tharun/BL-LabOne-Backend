package com.bridgelabz.labone.dto.response;

/**
 * KPI tiles of the project page (PRJ-03).
 *
 * @param inProgress    tasks in progress, including those in review
 * @param pending       tasks not started (TODO)
 * @param unassigned    open tasks without an assignee
 * @param overdue       open tasks past their deadline (IST)
 * @param loggedHours   hours logged against the project's tasks; project time without a task is not included
 * @param estimateHours sum of the task estimates
 */
public record ProjectKpiResponse(
        int totalTasks,
        int doneTasks,
        int donePercent,
        int inProgress,
        int inReview,
        int pending,
        int unassigned,
        int overdue,
        int blocked,
        double loggedHours,
        double estimateHours
) {
}
