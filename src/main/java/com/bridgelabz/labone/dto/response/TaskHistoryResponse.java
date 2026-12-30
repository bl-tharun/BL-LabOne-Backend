package com.bridgelabz.labone.dto.response;

import java.time.Instant;

/**
 * One status change of a task.
 *
 * @param fromStatus null for the first row, written when the task is created
 * @param source     MANUAL or TIMESHEET
 */
public record TaskHistoryResponse(
        String fromStatus,
        String toStatus,
        String source,
        String note,
        String changedBy,
        String changedByName,
        Instant changedAt
) {
}
