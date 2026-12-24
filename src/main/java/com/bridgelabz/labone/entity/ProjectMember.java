package com.bridgelabz.labone.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "project_member")
@IdClass(ProjectMemberId.class)
public class ProjectMember {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "project_id", length = 36, nullable = false)
    private String projectId;

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Column(name = "role", length = 100, nullable = false)
    private String role;

    @Column(name = "planned_hours_week", nullable = false)
    private Short plannedHoursWeek;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "added_by", length = 36, updatable = false)
    private String addedBy;

    @Column(name = "added_at", updatable = false)
    private Instant addedAt;

    public ProjectMember() {}

    public ProjectMember(String projectId, String userId, String role, Short plannedHoursWeek, String addedBy) {
        this.projectId = projectId;
        this.userId = userId;
        this.role = role;
        this.plannedHoursWeek = plannedHoursWeek;
        this.addedBy = addedBy;
    }

    @PrePersist
    protected void onCreate() {
        if (addedAt == null) {
            addedAt = Instant.now();
        }
    }

    public String getProjectId() { return projectId; }

    public String getUserId() { return userId; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public Short getPlannedHoursWeek() { return plannedHoursWeek; }
    public void setPlannedHoursWeek(Short plannedHoursWeek) { this.plannedHoursWeek = plannedHoursWeek; }

    public String getAddedBy() { return addedBy; }

    public Instant getAddedAt() { return addedAt; }
}
