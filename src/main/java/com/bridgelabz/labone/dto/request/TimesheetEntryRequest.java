package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class TimesheetEntryRequest {

    @NotBlank(message = "Timesheet day ID is required")
    private String timesheetDayId;

    @NotBlank(message = "Activity type is required")
    @Size(max = 30, message = "Activity type cannot exceed 30 characters")
    private String activityType;

    @Size(max = 36, message = "Project ID cannot exceed 36 characters")
    private String projectId;

    @Size(max = 36, message = "Task ID cannot exceed 36 characters")
    private String taskId;

    @Min(value = 1, message = "Minutes must be greater than zero")
    @Max(value = 960, message = "Minutes cannot exceed 960")
    private Short minutes;

    public TimesheetEntryRequest() {
    }

    public String getTimesheetDayId() {
        return timesheetDayId;
    }

    public void setTimesheetDayId(String timesheetDayId) {
        this.timesheetDayId = timesheetDayId;
    }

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
}