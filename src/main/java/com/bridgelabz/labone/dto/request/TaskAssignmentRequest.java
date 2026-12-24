package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request payload for assigning or reassigning a task (TSK-02).
 *
 * @param version the task version the caller last read
 */
public record TaskAssignmentRequest(
        @NotBlank(message = "Assignee is required")
        @Size(max = 36, message = "Assignee ID must not exceed 36 characters")
        String assigneeId,
        @NotNull(message = "Start date is required")
        LocalDate startDate,
        @NotNull(message = "Due date is required")
        LocalDate dueDate,
        @NotNull(message = "Priority is required")
        @Pattern(regexp = "HIGH|MEDIUM|LOW", message = "Priority must be HIGH, MEDIUM or LOW")
        String priority,
        @NotNull(message = "Version is required")
        Integer version
) {
}
