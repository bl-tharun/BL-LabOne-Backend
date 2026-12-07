package com.bridgelabz.labone.dto.response;

import java.time.LocalDate;

public class TimesheetEntryResponse {

    private String id;
    private String timesheetDayId;
    private String userId;
    private LocalDate workDate;
    private String activityType;
    private String projectId;
    private String taskId;
    private Short minutes;

    public TimesheetEntryResponse() {
    }

    public TimesheetEntryResponse(
            String id,
            String timesheetDayId,
            String userId,
            LocalDate workDate,
            String activityType,
            String projectId,
            String taskId,
            Short minutes) {

        this.id = id;
        this.timesheetDayId = timesheetDayId;
        this.userId = userId;
        this.workDate = workDate;
        this.activityType = activityType;
        this.projectId = projectId;
        this.taskId = taskId;
        this.minutes = minutes;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTimesheetDayId() {
        return timesheetDayId;
    }

    public void setTimesheetDayId(String timesheetDayId) {
        this.timesheetDayId = timesheetDayId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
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