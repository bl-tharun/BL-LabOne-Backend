package com.bridgelabz.labone.dashboard.laboverview;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Portable ANSI-SQL JDBC implementation for {@link CoeHeadDashboardRepository},
 * compatible with both MySQL/TiDB and PostgreSQL.
 */
@Repository
public class JdbcCoeHeadDashboardRepository implements CoeHeadDashboardRepository {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_DONE = "DONE";
    private static final List<String> CLOSED_LOG_STATUSES = List.of("SUBMITTED", "APPROVED", "AUTO_WRITTEN");

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcCoeHeadDashboardRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<CoeLabHeader> findCoeLabById(String coeLabId) {
        String sql = """
                SELECT c.id, c.code, c.name, l.name AS location_name
                  FROM coe_lab c
                  LEFT JOIN location l ON l.id = c.location_id
                 WHERE c.id = :coeLabId
                """;
        List<CoeLabHeader> rows = jdbc.query(sql, new MapSqlParameterSource("coeLabId", coeLabId), (rs, rowNum) ->
                new CoeLabHeader(
                        rs.getString("id"),
                        rs.getString("code"),
                        rs.getString("name"),
                        rs.getString("location_name")));
        return rows.stream().findFirst();
    }

    @Override
    public Optional<String> findCoeLabIdByHeadUserId(String headUserId) {
        String sql = """
                SELECT c.id
                  FROM coe_lab c
                 WHERE c.head_user_id = :headUserId
                 ORDER BY c.name ASC
                 LIMIT 1
                """;
        List<String> rows = jdbc.query(sql, new MapSqlParameterSource("headUserId", headUserId),
                (rs, rowNum) -> rs.getString("id"));
        return rows.stream().findFirst();
    }

    @Override
    public List<ScopedEngineerRow> findScopedEngineersInCoeLab(String coeLabId) {
        String sql = """
                SELECT u.id, u.full_name, u.designation_code, d.name AS designation_name,
                       l.name AS location_name, u.capacity_hours
                  FROM app_user u
                  JOIN designation d ON d.code = u.designation_code
                  LEFT JOIN location l ON l.id = u.location_id
                 WHERE u.status = :activeStatus
                   AND u.coe_lab_id = :coeLabId
                   AND d.logs_time = true
                 ORDER BY d.nrank DESC, u.full_name ASC
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("activeStatus", STATUS_ACTIVE)
                .addValue("coeLabId", coeLabId);
        return jdbc.query(sql, params, (rs, rowNum) ->
                new ScopedEngineerRow(
                        rs.getString("id"),
                        rs.getString("full_name"),
                        rs.getString("designation_code"),
                        rs.getString("designation_name"),
                        rs.getString("location_name"),
                        rs.getInt("capacity_hours")));
    }

    @Override
    public Map<String, ProjectAllocation> findActiveProjectAllocationsByUserIds(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        String sql = """
                SELECT pm.user_id,
                       COALESCE(SUM(pm.planned_hours_week), 0) AS planned_hours_week,
                       COUNT(DISTINCT pm.project_id) AS projects_count
                  FROM project_member pm
                  JOIN project p ON p.id = pm.project_id
                 WHERE pm.user_id IN (:userIds)
                   AND p.status = :activeStatus
                 GROUP BY pm.user_id
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("userIds", userIds)
                .addValue("activeStatus", STATUS_ACTIVE);
        Map<String, ProjectAllocation> result = new HashMap<>();
        jdbc.query(sql, params, rs -> {
            result.put(rs.getString("user_id"),
                    new ProjectAllocation(rs.getInt("planned_hours_week"), rs.getLong("projects_count")));
        });
        return result;
    }

    @Override
    public Map<String, Long> findOpenTaskCountsByUserIds(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        String sql = """
                SELECT t.assignee_id AS user_id,
                       COUNT(*) AS open_tasks_count
                  FROM task t
                  LEFT JOIN project p ON p.id = t.project_id
                 WHERE t.assignee_id IN (:userIds)
                   AND t.status <> :doneStatus
                   AND (t.project_id IS NULL OR p.status = :activeStatus)
                 GROUP BY t.assignee_id
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("userIds", userIds)
                .addValue("doneStatus", STATUS_DONE)
                .addValue("activeStatus", STATUS_ACTIVE);
        Map<String, Long> result = new HashMap<>();
        jdbc.query(sql, params, rs -> {
            result.put(rs.getString("user_id"), rs.getLong("open_tasks_count"));
        });
        return result;
    }

    @Override
    public TaskSummary findLabTaskSummary(String coeLabId, List<String> scopedEngineerIds, LocalDate todayIst) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("doneStatus", STATUS_DONE)
                .addValue("activeStatus", STATUS_ACTIVE)
                .addValue("coeLabId", coeLabId)
                .addValue("today", Date.valueOf(todayIst));

        StringBuilder sql = new StringBuilder("""
                SELECT COUNT(*) AS open_tasks_count,
                       COALESCE(SUM(CASE WHEN t.due_date < :today THEN 1 ELSE 0 END), 0) AS overdue_tasks_count
                  FROM task t
                  LEFT JOIN project p ON p.id = t.project_id
                  LEFT JOIN app_user u ON u.id = t.assignee_id
                 WHERE t.status <> :doneStatus
                   AND (t.project_id IS NULL OR p.status = :activeStatus)
                   AND (t.assignee_id IS NULL OR u.status = :activeStatus)
                """);

        if (scopedEngineerIds != null && !scopedEngineerIds.isEmpty()) {
            sql.append(" AND (p.coe_lab_id = :coeLabId OR t.assignee_id IN (:userIds))");
            params.addValue("userIds", scopedEngineerIds);
        } else {
            sql.append(" AND p.coe_lab_id = :coeLabId");
        }

        List<TaskSummary> rows = jdbc.query(sql.toString(), params, (rs, rowNum) ->
                new TaskSummary(rs.getLong("open_tasks_count"), rs.getLong("overdue_tasks_count")));
        return rows.isEmpty() ? TaskSummary.EMPTY : rows.get(0);
    }

    @Override
    public long countDailyLogsClosed(List<String> scopedEngineerIds, LocalDate workDate) {
        if (scopedEngineerIds == null || scopedEngineerIds.isEmpty()) {
            return 0L;
        }
        String sql = """
                SELECT COUNT(DISTINCT td.user_id)
                  FROM timesheet_day td
                 WHERE td.user_id IN (:userIds)
                   AND td.work_date = :workDate
                   AND td.status IN (:closedStatuses)
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("userIds", scopedEngineerIds)
                .addValue("workDate", Date.valueOf(workDate))
                .addValue("closedStatuses", CLOSED_LOG_STATUSES);
        Long count = jdbc.queryForObject(sql, params, Long.class);
        return count != null ? count : 0L;
    }
}
