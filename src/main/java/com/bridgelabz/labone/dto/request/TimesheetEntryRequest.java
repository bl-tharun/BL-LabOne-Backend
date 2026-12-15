package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for adding or updating a timesheet entry (TS-02).
 */
public class TimesheetEntryRequest {

    @NotBlank(message = "Activity type is required")
    @Size(max = 30, message = "Activity type must not exceed 30 characters")
    private String activityType;

    @Size(max = 36, message = "Project ID must not exceed 36 characters")
    private String projectId;

    @Size(max = 36, message = "Task ID must not exceed 36 characters")
    private String taskId;

    @NotNull(message = "Minutes is required")
    @Min(value = 30, message = "Minutes must be at least 30")
    @Max(value = 960, message = "Minutes must not exceed 960")
    private Short minutes;

    @Size(max = 20, message = "Work status must not exceed 20 characters")
    private String workStatus;

    @NotBlank(message = "Description is required")
    @Size(min = 3, max = 200, message = "Description must be between 3 and 200 characters")
    private String description;

    public String getActivityType() {
        return activityType;
    }

    public void setActivityType(String activityType) {
        this.activityType = activityType;
    }

    public String getProjectId() {
        return projectId;
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public Short getMinutes() {
        return minutes;
    }

    public void setMinutes(Short minutes) {
        this.minutes = minutes;
    }

    public String getWorkStatus() {
        return workStatus;
    }

    public void setWorkStatus(String workStatus) {
        this.workStatus = workStatus;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
