package com.bridgelabz.labone.dto.response;

import java.time.Instant;
import java.time.LocalDate;

public record TimesheetEntryResponse(
        String id,
        String timesheetDayId,
        LocalDate workDate,
        String activityType,
        String projectId,
        String projectName,
        String taskId,
        String taskTitle,
        Short minutes,
        String workStatus,
        String description,
        boolean autoAdded,
        Instant createdAt,
        Instant updatedAt
) {
}
