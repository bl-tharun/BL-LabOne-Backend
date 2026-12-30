package com.bridgelabz.labone.repository.impl;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.dto.response.TaskCandidateResponse;
import com.bridgelabz.labone.repository.TaskCandidateRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Locale;

@Repository
public class JdbcTaskCandidateRepository implements TaskCandidateRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcTaskCandidateRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Page<TaskCandidateResponse> findCandidates(ScopeContext scope, String taskId, String projectId, String q,
            Pageable pageable) {
        MapSqlParameterSource params = new MapSqlParameterSource("taskId", taskId)
                .addValue("projectId", projectId)
                .addValue("rank", scope.rank())
                .addValue("notStaffable", AppConstants.NOT_STAFFABLE_ROLES)
                .addValue("limit", pageable.getPageSize())
                .addValue("offset", pageable.getOffset());
        String where = " WHERE u.status = 'ACTIVE' AND d.nrank < :rank AND d.code NOT IN (:notStaffable)";
        if (!scope.orgWide()) {
            where += " AND u.id IN (:visibleUserIds)"; // never empty: it holds at least the caller
            params.addValue("visibleUserIds", scope.visibleUserIds());
        }
        if (q != null) {
            where += " AND (LOWER(u.full_name) LIKE :q OR LOWER(u.email) LIKE :q)";
            params.addValue("q", "%" + q.toLowerCase(Locale.ROOT) + "%");
        }

        Long total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM app_user u JOIN designation d ON d.code = u.designation_code" + where,
                params, Long.class);
        // Each total comes from its own subquery: joining the tables directly would multiply the rows.
        List<TaskCandidateResponse> candidates = jdbc.query("""
                SELECT u.id, u.full_name, u.designation_code, d.name AS designation_name, u.capacity_hours,
                       k.skill_names,
                       COALESCE(a.planned_hours, 0) AS planned_hours,
                       u.capacity_hours - COALESCE(a.planned_hours, 0) AS free_hours,
                       CASE WHEN m.user_id IS NULL THEN 0 ELSE 1 END AS is_member,
                       (SELECT COUNT(*) FROM task t
                         WHERE t.assignee_id = u.id AND t.status <> 'DONE') AS open_tasks
                  FROM app_user u
                  JOIN designation d ON d.code = u.designation_code
                  LEFT JOIN (SELECT us.user_id, COUNT(*) AS matched, SUM(us.level) AS total_level,
                                    GROUP_CONCAT(s.name ORDER BY s.name SEPARATOR '\n') AS skill_names
                               FROM task_skill ts
                               JOIN user_skill us ON us.skill_id = ts.skill_id
                               JOIN skill s ON s.id = ts.skill_id
                              WHERE ts.task_id = :taskId
                              GROUP BY us.user_id) k ON k.user_id = u.id
                  LEFT JOIN (SELECT pm.user_id, SUM(pm.planned_hours_week) AS planned_hours
                               FROM project_member pm
                               JOIN project p ON p.id = pm.project_id AND p.status = 'ACTIVE'
                              GROUP BY pm.user_id) a ON a.user_id = u.id
                  LEFT JOIN project_member m ON m.project_id = :projectId AND m.user_id = u.id
                """ + where + """

                 ORDER BY COALESCE(k.matched, 0) DESC, COALESCE(k.total_level, 0) DESC, free_hours DESC,
                          is_member DESC, u.full_name, u.id
                 LIMIT :limit OFFSET :offset
                """, params, (rs, rowNum) -> {
            String skillNames = rs.getString("skill_names");
            return new TaskCandidateResponse(
                    rs.getString("id"),
                    rs.getString("full_name"),
                    rs.getString("designation_code"),
                    rs.getString("designation_name"),
                    skillNames == null ? List.of() : List.of(skillNames.split("\n")),
                    rs.getInt("capacity_hours"),
                    rs.getInt("planned_hours"),
                    rs.getInt("free_hours"),
                    rs.getBoolean("is_member"),
                    rs.getInt("open_tasks"));
        });
        return new PageImpl<>(candidates, pageable, total == null ? 0 : total);
    }
}
