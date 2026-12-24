package com.bridgelabz.labone.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * @param loggedHours hours logged on the task by everyone, whatever the day's approval status (TSK-10)
 * @param overdue     not done and due before today in IST
 * @param version     send it back when updating the task; 409 if the task has changed since
 */
public record TaskResponse(
        String id,
        String projectId,
        String projectName,
        String title,
        String description,
        List<String> skills,
        String assigneeId,
        String assigneeName,
        String assignedBy,
        String assignedByName,
        Instant assignedAt,
        String status,
        String blockedReason,
        String priority,
        LocalDate startDate,
        LocalDate dueDate,
        LocalDate completedOn,
        BigDecimal estimateHours,
        double loggedHours,
        boolean overdue,
        String createdBy,
        Instant createdAt,
        Instant updatedAt,
        int version
) {
}
