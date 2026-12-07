package com.bridgelabz.labone.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(
        name = "timesheet_entry",
        indexes = {
                @Index(name = "idx_entry_user", columnList = "user_id"),
                @Index(name = "idx_entry_project", columnList = "project_id"),
                @Index(name = "idx_entry_task", columnList = "task_id")
        }
)
public class TimesheetEntry {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "timesheet_day_id", nullable = false)
    private TimesheetDay timesheetDay;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(name = "activity_type", length = 30, nullable = false)
    private String activityType;

    @Column(name = "project_id", length = 36)
    private String projectId;

    @Column(name = "task_id", length = 36)
    private String taskId;

    @Column(name = "minutes", nullable = false)
    private Short minutes;

    public TimesheetEntry() {
        this.id = UUID.randomUUID().toString();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public TimesheetDay getTimesheetDay() {
        return timesheetDay;
    }

    public void setTimesheetDay(TimesheetDay timesheetDay) {
        this.timesheetDay = timesheetDay;
    }

    public AppUser getUser() {
        return user;
    }

    public void setUser(AppUser user) {
        this.user = user;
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