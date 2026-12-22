package com.bridgelabz.labone.dto.response;

import java.time.Instant;

/**
 * A row of the project page's team table (PRJ-03).
 *
 * @param loggedHoursThisWeek hours logged on the project this week, including time without a task
 * @param openTasks           the member's tasks on this project that are not done
 */
public record ProjectTeamMemberResponse(
        String userId,
        String fullName,
        String designationCode,
        String locationId,
        String role,
        int plannedHoursWeek,
        boolean lead,
        Instant addedAt,
        double loggedHoursThisWeek,
        int openTasks
) {
}
