package com.bridgelabz.labone.repository.impl;

import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.repository.TimesheetReferenceRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * JDBC lookups and task-status transition sync against designation, project, task, and timesheet_day tables.
 */
@Repository
public class JdbcTimesheetReferenceRepository implements TimesheetReferenceRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcTimesheetReferenceRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean isLoggingDesignation(String designationCode) {
        if (designationCode == null || designationCode.isBlank()) {
            return false;
        }
        List<Boolean> flags = jdbc.query(
                "SELECT logs_time FROM designation WHERE code = :code",
                new MapSqlParameterSource("code", designationCode),
                (rs, rowNum) -> rs.getBoolean("logs_time"));
        return !flags.isEmpty() && Boolean.TRUE.equals(flags.get(0));
    }

    @Override
    public boolean isProjectAccessibleToUser(String projectId, String userId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM project p
                 WHERE p.id = :projectId
                   AND (
                       p.lead_id = :userId
                       OR EXISTS (
                           SELECT 1
                             FROM project_member pm
                            WHERE pm.project_id = p.id
                              AND pm.user_id = :userId
                       )
                   )
                """,
                new MapSqlParameterSource()
                        .addValue("projectId", projectId)
                        .addValue("userId", userId),
                Integer.class);
        return count != null && count > 0;
    }

    @Override
    public Optional<TaskRef> findTaskById(String taskId) {
        List<TaskRef> rows = jdbc.query(
                "SELECT id, project_id, assignee_id, status FROM task WHERE id = :id",
                new MapSqlParameterSource("id", taskId),
                (rs, rowNum) -> new TaskRef(
                        rs.getString("id"),
                        rs.getString("project_id"),
                        rs.getString("assignee_id"),
                        rs.getString("status")));
        return rows.stream().findFirst();
    }

    @Override
    public Map<String, String> findProjectNamesByIds(Collection<String> projectIds) {
        if (projectIds == null || projectIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> result = new HashMap<>();
        jdbc.query(
                "SELECT id, name FROM project WHERE id IN (:ids)",
                new MapSqlParameterSource("ids", projectIds),
                rs -> {
                    result.put(rs.getString("id"), rs.getString("name"));
                });
        return result;
    }

    @Override
    public Map<String, String> findTaskTitlesByIds(Collection<String> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> result = new HashMap<>();
        jdbc.query(
                "SELECT id, title FROM task WHERE id IN (:ids)",
                new MapSqlParameterSource("ids", taskIds),
                rs -> {
                    result.put(rs.getString("id"), rs.getString("title"));
                });
        return result;
    }

    @Override
    public void insertDraftDayIfAbsent(String dayId, String userId, LocalDate workDate) {
        jdbc.update("""
                INSERT INTO timesheet_day (id, user_id, work_date, status, total_minutes)
                VALUES (:id, :userId, :workDate, 'DRAFT', 0)
                ON DUPLICATE KEY UPDATE id = id
                """,
                new MapSqlParameterSource()
                        .addValue("id", dayId)
                        .addValue("userId", userId)
                        .addValue("workDate", Date.valueOf(workDate)));
    }

    @Override
    public Optional<TaskStatusChange> syncTaskStatusFromEntry(
            String taskId, String workStatus, String description, String changedByUserId) {
        if (taskId == null || workStatus == null) {
            return Optional.empty();
        }
        List<TaskDetails> rows = jdbc.query(
                "SELECT id, title, assignee_id, status, blocked_reason, version FROM task WHERE id = :id FOR UPDATE",
                new MapSqlParameterSource("id", taskId),
                (rs, rowNum) -> new TaskDetails(
                        rs.getString("id"),
                        rs.getString("title"),
                        rs.getString("assignee_id"),
                        rs.getString("status"),
                        rs.getString("blocked_reason"),
                        rs.getInt("version")));
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        TaskDetails current = rows.get(0);
        if (changedByUserId == null || !changedByUserId.equals(current.assigneeId())) {
            throw new BusinessRuleException("Only the task's assignee can update its status");
        }
        String nextStatus = resolveNextTaskStatus(current.status(), workStatus);
        if (nextStatus == null || nextStatus.equals(current.status())) {
            return Optional.empty();
        }

        String nextBlockedReason = "BLOCKED".equals(nextStatus)
                ? description
                : ("BLOCKED".equals(current.status()) ? null : current.blockedReason());

        if ("BLOCKED".equals(nextStatus)) {
            jdbc.update("""
                    UPDATE task
                       SET status = :status,
                           blocked_reason = :blockedReason,
                           version = version + 1
                     WHERE id = :id
                    """,
                    new MapSqlParameterSource()
                            .addValue("id", taskId)
                            .addValue("status", nextStatus)
                            .addValue("blockedReason", nextBlockedReason));
        } else if ("BLOCKED".equals(current.status())) {
            jdbc.update("""
                    UPDATE task
                       SET status = :status,
                           blocked_reason = NULL,
                           version = version + 1
                     WHERE id = :id
                    """,
                    new MapSqlParameterSource()
                            .addValue("id", taskId)
                            .addValue("status", nextStatus));
        } else {
            jdbc.update("""
                    UPDATE task
                       SET status = :status,
                           version = version + 1
                     WHERE id = :id
                    """,
                    new MapSqlParameterSource()
                            .addValue("id", taskId)
                            .addValue("status", nextStatus));
        }

        jdbc.update("""
                INSERT INTO task_status_history (task_id, from_status, to_status, source, note, changed_by)
                VALUES (:taskId, :fromStatus, :toStatus, 'TIMESHEET', :note, :changedBy)
                """,
                new MapSqlParameterSource()
                        .addValue("taskId", taskId)
                        .addValue("fromStatus", current.status())
                        .addValue("toStatus", nextStatus)
                        .addValue("note", description)
                        .addValue("changedBy", changedByUserId));

        return Optional.of(new TaskStatusChange(
                current.id(),
                current.title(),
                current.status(),
                nextStatus,
                current.blockedReason(),
                nextBlockedReason,
                current.version(),
                current.version() + 1));
    }

    private static String resolveNextTaskStatus(String currentStatus, String workStatus) {
        if (currentStatus == null || workStatus == null) {
            return null;
        }
        return switch (currentStatus) {
            case "TODO" -> switch (workStatus) {
                case "IN_PROGRESS" -> "IN_PROGRESS";
                case "COMPLETED" -> "IN_REVIEW";
                case "BLOCKED" -> "BLOCKED";
                default -> null;
            };
            case "IN_PROGRESS" -> switch (workStatus) {
                case "COMPLETED" -> "IN_REVIEW";
                case "BLOCKED" -> "BLOCKED";
                default -> null;
            };
            case "BLOCKED" -> switch (workStatus) {
                case "IN_PROGRESS" -> "IN_PROGRESS";
                case "COMPLETED" -> "IN_REVIEW";
                default -> null;
            };
            case "IN_REVIEW", "DONE" -> null;
            default -> null;
        };
    }

    private record TaskDetails(
            String id,
            String title,
            String assigneeId,
            String status,
            String blockedReason,
            int version
    ) {
    }
}
