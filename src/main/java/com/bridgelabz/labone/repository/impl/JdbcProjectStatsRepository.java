package com.bridgelabz.labone.repository.impl;

import com.bridgelabz.labone.dto.response.ProjectKpiResponse;
import com.bridgelabz.labone.repository.ProjectStatsRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * v_project_task_summary is not used for the KPIs: it has no in-review count and takes "today" from the database
 * clock (UTC), so a task would become overdue 5:30 hours late in IST.
 */
@Repository
public class JdbcProjectStatsRepository implements ProjectStatsRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcProjectStatsRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public ProjectKpiResponse findKpis(String projectId, LocalDate today) {
        // Logged minutes are a separate subquery: joining entries would count a task once per entry.
        return jdbc.queryForObject("""
                SELECT COUNT(*) AS total,
                       COALESCE(SUM(CASE WHEN t.status = 'DONE' THEN 1 ELSE 0 END), 0) AS done,
                       COALESCE(SUM(CASE WHEN t.status IN ('IN_PROGRESS', 'IN_REVIEW') THEN 1 ELSE 0 END), 0) AS in_progress,
                       COALESCE(SUM(CASE WHEN t.status = 'IN_REVIEW' THEN 1 ELSE 0 END), 0) AS in_review,
                       COALESCE(SUM(CASE WHEN t.status = 'TODO' THEN 1 ELSE 0 END), 0) AS pending,
                       COALESCE(SUM(CASE WHEN t.status = 'BLOCKED' THEN 1 ELSE 0 END), 0) AS blocked,
                       COALESCE(SUM(CASE WHEN t.status <> 'DONE' AND t.assignee_id IS NULL THEN 1 ELSE 0 END), 0) AS unassigned,
                       COALESCE(SUM(CASE WHEN t.status <> 'DONE' AND t.due_date < :today THEN 1 ELSE 0 END), 0) AS overdue,
                       COALESCE(SUM(t.estimate_hours), 0) AS estimate_hours,
                       (SELECT COALESCE(SUM(e.minutes), 0)
                          FROM timesheet_entry e
                          JOIN task et ON et.id = e.task_id
                         WHERE et.project_id = :projectId) AS logged_minutes
                  FROM task t
                 WHERE t.project_id = :projectId
                """,
                new MapSqlParameterSource("projectId", projectId).addValue("today", Date.valueOf(today)),
                (rs, rowNum) -> {
                    int total = rs.getInt("total");
                    int done = rs.getInt("done");
                    return new ProjectKpiResponse(
                            total,
                            done,
                            total == 0 ? 0 : (int) Math.round(done * 100.0 / total),
                            rs.getInt("in_progress"),
                            rs.getInt("in_review"),
                            rs.getInt("pending"),
                            rs.getInt("unassigned"),
                            rs.getInt("overdue"),
                            rs.getInt("blocked"),
                            rs.getInt("logged_minutes") / 60.0,
                            rs.getDouble("estimate_hours"));
                });
    }

    @Override
    public Map<String, Integer> findLoggedMinutesByUser(String projectId, LocalDate from, LocalDate to) {
        return queryByUser("""
                SELECT user_id, SUM(minutes) AS amount
                  FROM timesheet_entry
                 WHERE project_id = :projectId
                   AND work_date BETWEEN :from AND :to
                 GROUP BY user_id
                """,
                new MapSqlParameterSource("projectId", projectId)
                        .addValue("from", Date.valueOf(from))
                        .addValue("to", Date.valueOf(to)));
    }

    @Override
    public Map<String, Integer> findOpenTaskCountsByUser(String projectId) {
        return queryByUser("""
                SELECT assignee_id AS user_id, COUNT(*) AS amount
                  FROM task
                 WHERE project_id = :projectId
                   AND assignee_id IS NOT NULL
                   AND status <> 'DONE'
                 GROUP BY assignee_id
                """,
                new MapSqlParameterSource("projectId", projectId));
    }

    @Override
    public boolean hasTasks(String projectId) {
        return exists("SELECT 1 FROM task WHERE project_id = :projectId LIMIT 1", projectId);
    }

    @Override
    public boolean hasTimesheetEntries(String projectId) {
        return exists("SELECT 1 FROM timesheet_entry WHERE project_id = :projectId LIMIT 1", projectId);
    }

    @Override
    public int countOpenTasks(String projectId, String userId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM task
                 WHERE project_id = :projectId
                   AND assignee_id = :userId
                   AND status <> 'DONE'
                """,
                new MapSqlParameterSource("projectId", projectId).addValue("userId", userId),
                Integer.class);
        return count != null ? count : 0;
    }

    private boolean exists(String sql, String projectId) {
        return !jdbc.queryForList(sql, new MapSqlParameterSource("projectId", projectId), Integer.class).isEmpty();
    }

    private Map<String, Integer> queryByUser(String sql, MapSqlParameterSource params) {
        Map<String, Integer> result = new HashMap<>();
        jdbc.query(sql, params, rs -> {
            result.put(rs.getString("user_id"), rs.getInt("amount"));
        });
        return result;
    }
}
