package com.bridgelabz.labone.repository.impl;

import com.bridgelabz.labone.repository.TimesheetReferenceRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Portable MySQL/TiDB + PostgreSQL JDBC lookups against designation, project, and task tables.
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
    public boolean existsProjectById(String projectId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM project WHERE id = :id",
                new MapSqlParameterSource("id", projectId),
                Integer.class);
        return count != null && count > 0;
    }

    @Override
    public Optional<TaskRef> findTaskById(String taskId) {
        List<TaskRef> rows = jdbc.query(
                "SELECT id, project_id, status FROM task WHERE id = :id",
                new MapSqlParameterSource("id", taskId),
                (rs, rowNum) -> new TaskRef(
                        rs.getString("id"),
                        rs.getString("project_id"),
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
    public void syncTaskStatusFromEntry(String taskId, String workStatus, String description, String changedByUserId) {
        if (taskId == null || workStatus == null) {
            return;
        }
        Optional<TaskRef> currentOpt = findTaskById(taskId);
        if (currentOpt.isEmpty()) {
            return;
        }
        TaskRef current = currentOpt.get();
        String nextStatus = switch (workStatus) {
            case "COMPLETED" -> "IN_REVIEW";
            case "BLOCKED" -> "BLOCKED";
            case "IN_PROGRESS" -> "IN_PROGRESS";
            default -> null;
        };
        if (nextStatus == null || nextStatus.equals(current.status())) {
            return;
        }
        MapSqlParameterSource updateParams = new MapSqlParameterSource()
                .addValue("id", taskId)
                .addValue("status", nextStatus)
                .addValue("blockedReason", "BLOCKED".equals(nextStatus) ? description : null);
        if ("BLOCKED".equals(nextStatus)) {
            jdbc.update("UPDATE task SET status = :status, blocked_reason = :blockedReason WHERE id = :id", updateParams);
        } else {
            jdbc.update("UPDATE task SET status = :status WHERE id = :id", updateParams);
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
    }
}
