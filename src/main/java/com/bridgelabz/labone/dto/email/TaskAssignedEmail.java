package com.bridgelabz.labone.dto.email;

import java.time.LocalDate;

/**
 * Tells an engineer that a task was assigned to them.
 *
 * @param recipientId    the new assignee
 * @param assignedByName full name of the person who assigned it
 * @param priority       HIGH, MEDIUM or LOW
 */
public record TaskAssignedEmail(
        String recipientId,
        String taskTitle,
        String projectName,
        String assignedByName,
        LocalDate startDate,
        LocalDate dueDate,
        String priority
) implements EmailNotification {
}
