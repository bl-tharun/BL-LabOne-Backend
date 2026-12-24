package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload for changing a task's status (TSK-06).
 *
 * @param reason required for BLOCKED; for the other statuses an optional note kept in the history
 */
public record TaskStatusRequest(
        @NotBlank(message = "Status is required")
        @Pattern(regexp = "TODO|IN_PROGRESS|BLOCKED|IN_REVIEW|DONE",
                message = "Status must be TODO, IN_PROGRESS, BLOCKED, IN_REVIEW or DONE")
        String status,
        @Size(max = 2000, message = "Reason must not exceed 2000 characters")
        String reason
) {
}
