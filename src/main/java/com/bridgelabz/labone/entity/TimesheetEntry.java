package com.bridgelabz.labone.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Individual activity entry within a timesheet_day (timesheet_entry table in V1 schema).
 */
@Entity
@Table(name = "timesheet_entry")
public class TimesheetEntry {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "timesheet_day_id", length = 36, nullable = false)
    private String timesheetDayId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(name = "activity_type", length = 30, nullable = false)
    private String activityType;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "project_id", length = 36)
    private String projectId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "task_id", length = 36)
    private String taskId;

    @Column(name = "minutes", nullable = false)
    private Short minutes;

    @Column(name = "work_status", length = 20)
    private String workStatus;

    @Column(name = "description", length = 200, nullable = false)
    private String description;

    @Column(name = "auto_added", nullable = false)
    private Boolean autoAdded = Boolean.FALSE;

    @Column(name = "created_at", updatable = false,
            columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP")
    private Instant createdAt;

    @Column(name = "updated_at",
            columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP")
    private Instant updatedAt;

    public TimesheetEntry() {
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID().toString();
        }
        if (this.autoAdded == null) {
            this.autoAdded = Boolean.FALSE;
        }
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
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

    public Boolean getAutoAdded() {
        return autoAdded;
    }

    public void setAutoAdded(Boolean autoAdded) {
        this.autoAdded = autoAdded;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
