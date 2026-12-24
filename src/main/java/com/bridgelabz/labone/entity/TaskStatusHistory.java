package com.bridgelabz.labone.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "task_status_history")
public class TaskStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "task_id", length = 36, nullable = false)
    private String taskId;

    @Column(name = "from_status", length = 20)
    private String fromStatus;

    @Column(name = "to_status", length = 20, nullable = false)
    private String toStatus;

    @Column(name = "source", length = 20, nullable = false)
    private String source;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "changed_by", length = 36)
    private String changedBy;

    // Set by the database, as for the rows the timesheet writes
    @Column(name = "changed_at", insertable = false, updatable = false)
    private Instant changedAt;

    protected TaskStatusHistory() {}

    public TaskStatusHistory(String taskId, String fromStatus, String toStatus, String source, String note,
            String changedBy) {
        this.taskId = taskId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.source = source;
        this.note = note;
        this.changedBy = changedBy;
    }

    public String getTaskId() { return taskId; }
    public String getFromStatus() { return fromStatus; }
    public String getToStatus() { return toStatus; }
    public String getSource() { return source; }
    public String getNote() { return note; }
    public String getChangedBy() { return changedBy; }
    public Instant getChangedAt() { return changedAt; }
}
