package com.bridgelabz.labone.dto.email;

import java.time.Instant;

/**
 * Tells someone who can help that a task has been blocked for 2 days.
 *
 * @param recipientId   who should act on it: the project lead, or the lead's manager when the lead is the assignee
 * @param assigneeName  full name of the assignee, or null when the task has none
 * @param blockedReason the reason given when the task was blocked
 */
public record TaskBlockedEmail(
        String recipientId,
        String taskTitle,
        String projectName,
        String assigneeName,
        String blockedReason,
        Instant blockedSince
) implements EmailNotification {
}
