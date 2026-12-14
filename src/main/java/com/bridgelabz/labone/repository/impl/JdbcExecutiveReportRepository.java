package com.bridgelabz.labone.repository.impl;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.response.reports.EngineerWorkloadResponse;
import com.bridgelabz.labone.dto.response.reports.ExecutiveHeadcountResponse;
import com.bridgelabz.labone.dto.response.reports.ExecutiveKpiResponse;
import com.bridgelabz.labone.dto.response.reports.HeadcountEmployeeItemResponse;
import com.bridgelabz.labone.repository.ExecutiveReportRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * JDBC implementation using strictly portable ANSI SQL compatible with both MySQL/TiDB and PostgreSQL.
 */
@Repository
public class JdbcExecutiveReportRepository implements ExecutiveReportRepository {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_DONE = "DONE";
    private static final int WORKING_DAYS_PER_WEEK = 6;

    private static final Map<String, String> EMPLOYEE_SORT_COLUMNS = Map.of(
            "fullName", "u.full_name",
            "email", "u.email",
            "designationCode", "u.designation_code",
            "rank", "d.nrank",
            "capacityHours", "u.capacity_hours",
            "locationName", "l.name",
            "coeLabName", "c.name"
    );

    private static final Map<String, String> WORKLOAD_USER_SORT_COLUMNS = Map.of(
            "fullName", "u.full_name",
            "designationCode", "u.designation_code",
            "rank", "d.nrank",
            "capacityHours", "u.capacity_hours"
    );

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcExecutiveReportRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean existsLocationByCode(String code) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM location WHERE UPPER(code) = :code",
                new MapSqlParameterSource("code", code.strip().toUpperCase(Locale.ROOT)),
                Integer.class);
        return count != null && count > 0;
    }

    @Override
    public boolean existsCoeLabByCode(String code) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM coe_lab WHERE UPPER(code) = :code",
                new MapSqlParameterSource("code", code.strip().toUpperCase(Locale.ROOT)),
                Integer.class);
        return count != null && count > 0;
    }

    @Override
    public Optional<Short> findDesignationRankByCode(String code) {
        List<Short> ranks = jdbc.query(
                "SELECT nrank FROM designation WHERE UPPER(code) = :code",
                new MapSqlParameterSource("code", code.strip().toUpperCase(Locale.ROOT)),
                (rs, rowNum) -> rs.getShort("nrank"));
        return ranks.stream().findFirst();
    }

    @Override
    public List<ExecutiveHeadcountResponse.CoeLabCount> findAllCoeLabsOrdered() {
        String sql = """
                SELECT c.id, c.code, c.name, l.code AS location_code, l.name AS location_name
                  FROM coe_lab c
                  JOIN location l ON l.id = c.location_id
                 ORDER BY c.name ASC
                """;
        return jdbc.query(sql, new MapSqlParameterSource(), (rs, rowNum) ->
                new ExecutiveHeadcountResponse.CoeLabCount(
                        rs.getString("id"),
                        rs.getString("code"),
                        rs.getString("name"),
                        rs.getString("location_code"),
                        rs.getString("location_name"),
                        0L));
    }

    @Override
    public List<ExecutiveHeadcountResponse.LocationCount> findAllLocationsOrdered() {
        String sql = """
                SELECT l.id, l.code, l.name
                  FROM location l
                 ORDER BY l.name ASC
                """;
        return jdbc.query(sql, new MapSqlParameterSource(), (rs, rowNum) ->
                new ExecutiveHeadcountResponse.LocationCount(
                        rs.getString("id"),
                        rs.getString("code"),
                        rs.getString("name"),
                        0L,
                        false));
    }

    @Override
    public List<DesignationRef> findAllDesignationsOrdered() {
        String sql = """
                SELECT d.code, d.name, d.nrank
                  FROM designation d
                 ORDER BY d.nrank DESC, d.code ASC
                """;
        return jdbc.query(sql, new MapSqlParameterSource(), (rs, rowNum) ->
                new DesignationRef(
                        rs.getString("code"),
                        rs.getString("name"),
                        rs.getShort("nrank")));
    }

    @Override
    public List<CoeCountRow> countActiveUsersByCoeLab(
            boolean orgWide,
            Set<String> visibleUserIds,
            String locationCode,
            String coeCode,
            Boolean outsideCoe) {
        if (!orgWide && (visibleUserIds == null || visibleUserIds.isEmpty())) {
            return List.of();
        }
        MapSqlParameterSource params = new MapSqlParameterSource();
        StringBuilder sql = new StringBuilder("""
                SELECT c.code AS coe_code, COUNT(*) AS cnt
                  FROM app_user u
                  LEFT JOIN coe_lab c ON c.id = u.coe_lab_id
                  LEFT JOIN location l ON l.id = u.location_id
                 WHERE u.status = :activeStatus
                """);
        params.addValue("activeStatus", STATUS_ACTIVE);
        appendUserScopeAndOrgFilters(sql, params, orgWide, visibleUserIds, locationCode, coeCode, outsideCoe);
        sql.append(" GROUP BY c.code");

        return jdbc.query(sql.toString(), params, (rs, rowNum) ->
                new CoeCountRow(rs.getString("coe_code"), rs.getLong("cnt")));
    }

    @Override
    public List<LocationCountRow> countActiveUsersByLocation(
            boolean orgWide,
            Set<String> visibleUserIds,
            String coeCode,
            Boolean outsideCoe) {
        if (!orgWide && (visibleUserIds == null || visibleUserIds.isEmpty())) {
            return List.of();
        }
        MapSqlParameterSource params = new MapSqlParameterSource();
        StringBuilder sql = new StringBuilder("""
                SELECT l.code AS location_code, COUNT(*) AS cnt
                  FROM app_user u
                  LEFT JOIN coe_lab c ON c.id = u.coe_lab_id
                  LEFT JOIN location l ON l.id = u.location_id
                 WHERE u.status = :activeStatus
                """);
        params.addValue("activeStatus", STATUS_ACTIVE);
        appendUserScopeAndOrgFilters(sql, params, orgWide, visibleUserIds, null, coeCode, outsideCoe);
        sql.append(" GROUP BY l.code");

        return jdbc.query(sql.toString(), params, (rs, rowNum) ->
                new LocationCountRow(rs.getString("location_code"), rs.getLong("cnt")));
    }

    @Override
    public List<MatrixCellRow> countDesignationCoeMatrix(
            boolean orgWide,
            Set<String> visibleUserIds,
            String locationCode,
            String coeCode,
            Boolean outsideCoe) {
        if (!orgWide && (visibleUserIds == null || visibleUserIds.isEmpty())) {
            return List.of();
        }
        MapSqlParameterSource params = new MapSqlParameterSource();
        StringBuilder sql = new StringBuilder("""
                SELECT u.designation_code, c.code AS coe_code, COUNT(*) AS cnt
                  FROM app_user u
                  LEFT JOIN coe_lab c ON c.id = u.coe_lab_id
                  LEFT JOIN location l ON l.id = u.location_id
                 WHERE u.status = :activeStatus
                """);
        params.addValue("activeStatus", STATUS_ACTIVE);
        appendUserScopeAndOrgFilters(sql, params, orgWide, visibleUserIds, locationCode, coeCode, outsideCoe);
        sql.append(" GROUP BY u.designation_code, c.code");

        return jdbc.query(sql.toString(), params, (rs, rowNum) ->
                new MatrixCellRow(
                        rs.getString("designation_code"),
                        rs.getString("coe_code"),
                        rs.getLong("cnt")));
    }

    @Override
    public Page<HeadcountEmployeeItemResponse> findHeadcountEmployees(
            boolean orgWide,
            Set<String> visibleUserIds,
            String designationCode,
            String coeCode,
            Boolean outsideCoe,
            String locationCode,
            String q,
            Pageable pageable) {
        if (!orgWide && (visibleUserIds == null || visibleUserIds.isEmpty())) {
            return Page.empty(pageable);
        }

        MapSqlParameterSource params = new MapSqlParameterSource("activeStatus", STATUS_ACTIVE);
        StringBuilder whereClause = new StringBuilder(" WHERE u.status = :activeStatus");
        appendUserScopeAndOrgFilters(whereClause, params, orgWide, visibleUserIds, locationCode, coeCode, outsideCoe);

        if (designationCode != null && !designationCode.isBlank()) {
            whereClause.append(" AND UPPER(u.designation_code) = :designationCode");
            params.addValue("designationCode", designationCode.strip().toUpperCase(Locale.ROOT));
        }
        if (q != null && !q.isBlank()) {
            whereClause.append(" AND (LOWER(u.full_name) LIKE :q OR LOWER(u.email) LIKE :q)");
            params.addValue("q", "%" + q.strip().toLowerCase(Locale.ROOT) + "%");
        }

        String fromClause = """
                 FROM app_user u
                 JOIN designation d ON d.code = u.designation_code
                 LEFT JOIN location l ON l.id = u.location_id
                 LEFT JOIN coe_lab c ON c.id = u.coe_lab_id
                 LEFT JOIN app_user m ON m.id = u.manager_id
                """;

        Long totalObj = jdbc.queryForObject("SELECT COUNT(*)" + fromClause + whereClause, params, Long.class);
        long total = totalObj != null ? totalObj : 0L;
        if (total == 0L) {
            return new PageImpl<>(List.of(), pageable, 0L);
        }

        String orderBy = buildOrderBy(pageable.getSort(), EMPLOYEE_SORT_COLUMNS, "d.nrank DESC, u.full_name ASC");
        String dataSql = """
                SELECT u.id, u.full_name, u.email, u.designation_code, d.name AS designation_name,
                       l.code AS location_code, l.name AS location_name,
                       c.code AS coe_lab_code, c.name AS coe_lab_name,
                       m.full_name AS manager_name, u.capacity_hours, u.status
                """ + fromClause + whereClause + " ORDER BY " + orderBy + " LIMIT :limit OFFSET :offset";

        params.addValue("limit", pageable.getPageSize());
        params.addValue("offset", pageable.getOffset());

        List<HeadcountEmployeeItemResponse> rows = jdbc.query(dataSql, params, (rs, rowNum) ->
                new HeadcountEmployeeItemResponse(
                        rs.getString("id"),
                        rs.getString("full_name"),
                        rs.getString("email"),
                        rs.getString("designation_code"),
                        rs.getString("designation_name"),
                        rs.getString("location_code"),
                        rs.getString("location_name"),
                        rs.getString("coe_lab_code"),
                        rs.getString("coe_lab_name"),
                        rs.getString("manager_name"),
                        rs.getInt("capacity_hours"),
                        rs.getString("status")));

        return new PageImpl<>(rows, pageable, total);
    }

    @Override
    public WorkloadKpiSummary findWorkloadSummaryForKpis(
            boolean orgWide,
            Set<String> visibleUserIds,
            LocalDate fromDate,
            LocalDate toDate,
            int workingDays,
            String locationCode,
            String coeCode) {
        if (!orgWide && (visibleUserIds == null || visibleUserIds.isEmpty())) {
            return new WorkloadKpiSummary(0L, 0L, 0L, 0L);
        }

        MapSqlParameterSource userParams = new MapSqlParameterSource("activeStatus", STATUS_ACTIVE);
        StringBuilder userSql = new StringBuilder("""
                SELECT u.id, u.capacity_hours
                  FROM app_user u
                  JOIN designation d ON d.code = u.designation_code
                  LEFT JOIN location l ON l.id = u.location_id
                  LEFT JOIN coe_lab c ON c.id = u.coe_lab_id
                 WHERE u.status = :activeStatus
                   AND d.logs_time = true
                """);
        appendUserScopeAndOrgFilters(userSql, userParams, orgWide, visibleUserIds, locationCode, coeCode, null);

        List<UserBaseRow> users = jdbc.query(userSql.toString(), userParams, (rs, rowNum) ->
                new UserBaseRow(
                        rs.getString("id"), rs.getString("id"), null, null, null, null, null,
                        rs.getInt("capacity_hours")));
        if (users.isEmpty()) {
            return new WorkloadKpiSummary(0L, 0L, 0L, 0L);
        }

        List<String> userIds = users.stream().map(UserBaseRow::id).toList();
        Map<String, TimesheetAgg> timesheets = fetchTimesheetAggsForUsers(userIds, fromDate, toDate);

        long totalCapacityHours = 0L;
        long totalActualMinutes = 0L;
        long overCapacity = 0L;
        long underCapacity = 0L;

        for (UserBaseRow u : users) {
            totalCapacityHours += u.capacityHours();
            long actualMinutes = timesheets.getOrDefault(u.id(), TimesheetAgg.EMPTY).totalMinutes();
            totalActualMinutes += actualMinutes;
            double scaledCapMinutes = (u.capacityHours() * 60.0 * workingDays) / WORKING_DAYS_PER_WEEK;
            if (scaledCapMinutes > 0.0) {
                if (actualMinutes > scaledCapMinutes) {
                    overCapacity++;
                } else if (actualMinutes < scaledCapMinutes) {
                    underCapacity++;
                }
            }
        }
        return new WorkloadKpiSummary(totalCapacityHours, totalActualMinutes, overCapacity, underCapacity);
    }

    @Override
    public TaskKpiSummary findTaskSummaryForKpis(
            boolean orgWide,
            Set<String> visibleUserIds,
            LocalDate asOfDate,
            String locationCode,
            String coeCode) {
        if (!orgWide && (visibleUserIds == null || visibleUserIds.isEmpty())) {
            return new TaskKpiSummary(0L, 0L);
        }

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("doneStatus", STATUS_DONE)
                .addValue("activeStatus", STATUS_ACTIVE)
                .addValue("today", Date.valueOf(asOfDate));

        StringBuilder sql = new StringBuilder("""
                SELECT COUNT(*) AS open_tasks,
                       COALESCE(SUM(CASE WHEN t.due_date < :today THEN 1 ELSE 0 END), 0) AS overdue_tasks
                  FROM task t
                  LEFT JOIN project p ON p.id = t.project_id
                  LEFT JOIN coe_lab pc ON pc.id = p.coe_lab_id
                  LEFT JOIN location pl ON pl.id = pc.location_id
                  LEFT JOIN app_user u ON u.id = t.assignee_id
                  LEFT JOIN location ul ON ul.id = u.location_id
                  LEFT JOIN coe_lab uc ON uc.id = u.coe_lab_id
                 WHERE t.status <> :doneStatus
                   AND (t.project_id IS NULL OR p.status = :activeStatus)
                   AND (t.assignee_id IS NULL OR u.status = :activeStatus)
                """);

        if (!orgWide) {
            sql.append(" AND (t.assignee_id IN (:visibleUserIds) OR (t.assignee_id IS NULL AND (p.lead_id IN (:visibleUserIds) OR pc.head_user_id IN (:visibleUserIds))))");
            params.addValue("visibleUserIds", visibleUserIds);
        }
        if (locationCode != null && !locationCode.isBlank()) {
            String normLoc = locationCode.strip().toUpperCase(Locale.ROOT);
            if (AppConstants.NO_LOCATION_CODE.equals(normLoc)) {
                sql.append(" AND COALESCE(u.location_id, pc.location_id) IS NULL");
            } else if (!AppConstants.ALL_LOCATIONS_CODE.equals(normLoc)) {
                sql.append(" AND UPPER(COALESCE(ul.code, pl.code)) = :locationCode");
                params.addValue("locationCode", normLoc);
            }
        }
        if (coeCode != null && !coeCode.isBlank()) {
            sql.append(" AND UPPER(COALESCE(uc.code, pc.code)) = :coeCode");
            params.addValue("coeCode", coeCode.strip().toUpperCase(Locale.ROOT));
        }

        List<TaskKpiSummary> rows = jdbc.query(sql.toString(), params, (rs, rowNum) ->
                new TaskKpiSummary(rs.getLong("open_tasks"), rs.getLong("overdue_tasks")));
        return rows.isEmpty() ? new TaskKpiSummary(0L, 0L) : rows.get(0);
    }

    @Override
    public long countActiveProjects(
            boolean orgWide,
            Set<String> visibleUserIds,
            String locationCode,
            String coeCode) {
        if (!orgWide && (visibleUserIds == null || visibleUserIds.isEmpty())) {
            return 0L;
        }

        MapSqlParameterSource params = new MapSqlParameterSource("projectActiveStatus", STATUS_ACTIVE);
        StringBuilder sql = new StringBuilder("""
                SELECT COUNT(DISTINCT p.id)
                  FROM project p
                  LEFT JOIN coe_lab c ON c.id = p.coe_lab_id
                  LEFT JOIN location l ON l.id = c.location_id
                """);
        if (!orgWide) {
            sql.append(" LEFT JOIN project_member pm ON pm.project_id = p.id");
        }
        sql.append(" WHERE p.status = :projectActiveStatus");

        if (!orgWide) {
            sql.append(" AND (pm.user_id IN (:visibleUserIds) OR p.lead_id IN (:visibleUserIds))");
            params.addValue("visibleUserIds", visibleUserIds);
        }
        if (locationCode != null && !locationCode.isBlank()) {
            String normLoc = locationCode.strip().toUpperCase(Locale.ROOT);
            if (AppConstants.NO_LOCATION_CODE.equals(normLoc)) {
                sql.append(" AND p.coe_lab_id IS NULL");
            } else if (!AppConstants.ALL_LOCATIONS_CODE.equals(normLoc)) {
                sql.append(" AND UPPER(l.code) = :locationCode");
                params.addValue("locationCode", normLoc);
            }
        }
        if (coeCode != null && !coeCode.isBlank()) {
            sql.append(" AND UPPER(c.code) = :coeCode");
            params.addValue("coeCode", coeCode.strip().toUpperCase(Locale.ROOT));
        }

        Long count = jdbc.queryForObject(sql.toString(), params, Long.class);
        return count != null ? count : 0L;
    }

    @Override
    public ExecutiveKpiResponse.DailyLogCompletion findDailyLogCompletion(
            boolean orgWide,
            Set<String> visibleUserIds,
            LocalDate asOfDate,
            String locationCode,
            String coeCode) {
        if (!orgWide && (visibleUserIds == null || visibleUserIds.isEmpty())) {
            return new ExecutiveKpiResponse.DailyLogCompletion(0L, 0L, 0.0, asOfDate);
        }

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("activeStatus", STATUS_ACTIVE)
                .addValue("workDate", Date.valueOf(asOfDate));

        StringBuilder sql = new StringBuilder("""
                SELECT COUNT(*) AS expected_count,
                       COALESCE(SUM(CASE WHEN td.status IN ('SUBMITTED', 'APPROVED', 'AUTO_WRITTEN') THEN 1 ELSE 0 END), 0) AS logged_count
                  FROM app_user u
                  JOIN designation d ON d.code = u.designation_code
                  LEFT JOIN location l ON l.id = u.location_id
                  LEFT JOIN coe_lab c ON c.id = u.coe_lab_id
                  LEFT JOIN timesheet_day td ON td.user_id = u.id AND td.work_date = :workDate
                 WHERE u.status = :activeStatus
                   AND d.logs_time = true
                """);
        appendUserScopeAndOrgFilters(sql, params, orgWide, visibleUserIds, locationCode, coeCode, null);

        List<ExecutiveKpiResponse.DailyLogCompletion> rows = jdbc.query(sql.toString(), params, (rs, rowNum) -> {
            long expected = rs.getLong("expected_count");
            long logged = rs.getLong("logged_count");
            double pct = expected > 0 ? Math.round((logged * 10000.0) / expected) / 100.0 : 0.0;
            return new ExecutiveKpiResponse.DailyLogCompletion(logged, expected, pct, asOfDate);
        });
        return rows.isEmpty()
                ? new ExecutiveKpiResponse.DailyLogCompletion(0L, 0L, 0.0, asOfDate)
                : rows.get(0);
    }

    @Override
    public Page<EngineerWorkloadResponse> findEngineerWorkload(
            boolean orgWide,
            Set<String> visibleUserIds,
            LocalDate fromDate,
            LocalDate toDate,
            int workingDays,
            String locationCode,
            String coeCode,
            String q,
            Pageable pageable) {
        if (!orgWide && (visibleUserIds == null || visibleUserIds.isEmpty())) {
            return Page.empty(pageable);
        }

        MapSqlParameterSource params = new MapSqlParameterSource("activeStatus", STATUS_ACTIVE);
        StringBuilder whereClause = new StringBuilder(" WHERE u.status = :activeStatus AND d.logs_time = true");
        appendUserScopeAndOrgFilters(whereClause, params, orgWide, visibleUserIds, locationCode, coeCode, null);

        if (q != null && !q.isBlank()) {
            whereClause.append(" AND (LOWER(u.full_name) LIKE :q OR LOWER(u.email) LIKE :q)");
            params.addValue("q", "%" + q.strip().toLowerCase(Locale.ROOT) + "%");
        }

        String userFrom = """
                 FROM app_user u
                 JOIN designation d ON d.code = u.designation_code
                 LEFT JOIN location l ON l.id = u.location_id
                 LEFT JOIN coe_lab c ON c.id = u.coe_lab_id
                """;

        Long totalObj = jdbc.queryForObject("SELECT COUNT(*)" + userFrom + whereClause, params, Long.class);
        long total = totalObj != null ? totalObj : 0L;
        if (total == 0L) {
            return new PageImpl<>(List.of(), pageable, 0L);
        }

        boolean userLevelSortOnly = isUserLevelSort(pageable.getSort());
        String orderBy = buildOrderBy(pageable.getSort(), WORKLOAD_USER_SORT_COLUMNS, "d.nrank DESC, u.full_name ASC");
        StringBuilder userSql = new StringBuilder("""
                SELECT u.id, u.full_name, u.email, u.designation_code,
                       d.name AS designation_name, l.name AS location_name, c.name AS coe_lab_name,
                       u.capacity_hours
                """).append(userFrom).append(whereClause).append(" ORDER BY ").append(orderBy);

        // shortcut: a computed-column sort (utilisation, hours, tasks, projects) loads and aggregates every
        // in-scope logging user, then pages in memory; fine at a few hundred users, move the sort into SQL
        // (join the per-user aggregates, ORDER BY + LIMIT) before the NFR-01 load test.
        if (userLevelSortOnly) {
            userSql.append(" LIMIT :limit OFFSET :offset");
            params.addValue("limit", pageable.getPageSize());
            params.addValue("offset", pageable.getOffset());
        }

        List<UserBaseRow> userRows = jdbc.query(userSql.toString(), params, (rs, rowNum) ->
                new UserBaseRow(
                        rs.getString("id"),
                        rs.getString("full_name"),
                        rs.getString("email"),
                        rs.getString("designation_code"),
                        rs.getString("designation_name"),
                        rs.getString("location_name"),
                        rs.getString("coe_lab_name"),
                        rs.getInt("capacity_hours")));

        if (userRows.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, total);
        }

        // Aggregate only for the fetched user IDs so ix_entry_user_date, ix_member_user, and ix_task_assignee_status are used.
        List<String> targetUserIds = userRows.stream().map(UserBaseRow::id).toList();
        Map<String, ProjectAgg> projectAggs = fetchProjectAggsForUsers(targetUserIds);
        Map<String, Long> openTaskCounts = fetchOpenTaskCountsForUsers(targetUserIds);
        Map<String, TimesheetAgg> timesheetAggs = fetchTimesheetAggsForUsers(targetUserIds, fromDate, toDate);

        List<EngineerWorkloadResponse> assembled = new ArrayList<>(userRows.size());
        for (UserBaseRow u : userRows) {
            ProjectAgg pm = projectAggs.getOrDefault(u.id(), ProjectAgg.EMPTY);
            long openTasks = openTaskCounts.getOrDefault(u.id(), 0L);
            TimesheetAgg ts = timesheetAggs.getOrDefault(u.id(), TimesheetAgg.EMPTY);

            int weeklyCapacity = u.capacityHours();
            double actualHours = Math.round((ts.totalMinutes() / 60.0) * 100.0) / 100.0;
            double classHours = Math.round((ts.classMinutes() / 60.0) * 100.0) / 100.0;
            double scaledCapMinutes = (weeklyCapacity * 60.0 * workingDays) / WORKING_DAYS_PER_WEEK;
            double utilisationPercent = scaledCapMinutes > 0.0
                    ? Math.round(((ts.totalMinutes() * 100.0) / scaledCapMinutes) * 100.0) / 100.0
                    : 0.0;
            boolean overCapacity = scaledCapMinutes > 0.0 && ts.totalMinutes() > scaledCapMinutes;
            boolean underCapacity = scaledCapMinutes > 0.0 && ts.totalMinutes() < scaledCapMinutes;

            assembled.add(new EngineerWorkloadResponse(
                    u.id(),
                    u.fullName(),
                    u.email(),
                    u.designationCode(),
                    u.designationName(),
                    u.locationName(),
                    u.coeLabName(),
                    weeklyCapacity,
                    pm.plannedHoursWeek(),
                    actualHours,
                    utilisationPercent,
                    classHours,
                    ts.classSessions(),
                    pm.activeProjectsCount(),
                    openTasks,
                    overCapacity,
                    underCapacity));
        }

        if (!userLevelSortOnly) {
            sortWorkloadRows(assembled, pageable.getSort());
            int start = (int) Math.min(pageable.getOffset(), assembled.size());
            int end = Math.min(start + pageable.getPageSize(), assembled.size());
            return new PageImpl<>(assembled.subList(start, end), pageable, total);
        }

        return new PageImpl<>(assembled, pageable, total);
    }

    private Map<String, ProjectAgg> fetchProjectAggsForUsers(List<String> userIds) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("activeStatus", STATUS_ACTIVE)
                .addValue("userIds", userIds);
        String sql = """
                SELECT pm.user_id,
                       COUNT(DISTINCT pm.project_id) AS active_projects_count,
                       COALESCE(SUM(pm.planned_hours_week), 0) AS planned_hours_week
                  FROM project_member pm
                  JOIN project p ON p.id = pm.project_id AND p.status = :activeStatus
                 WHERE pm.user_id IN (:userIds)
                 GROUP BY pm.user_id
                """;
        Map<String, ProjectAgg> map = new HashMap<>();
        jdbc.query(sql, params, rs -> {
            map.put(rs.getString("user_id"),
                    new ProjectAgg(rs.getLong("active_projects_count"), rs.getInt("planned_hours_week")));
        });
        return map;
    }

    private Map<String, Long> fetchOpenTaskCountsForUsers(List<String> userIds) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("doneStatus", STATUS_DONE)
                .addValue("activeStatus", STATUS_ACTIVE)
                .addValue("userIds", userIds);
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
        Map<String, Long> map = new HashMap<>();
        jdbc.query(sql, params, rs -> {
            map.put(rs.getString("user_id"), rs.getLong("open_tasks_count"));
        });
        return map;
    }

    private Map<String, TimesheetAgg> fetchTimesheetAggsForUsers(
            List<String> userIds, LocalDate fromDate, LocalDate toDate) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("userIds", userIds)
                .addValue("fromDate", Date.valueOf(fromDate))
                .addValue("toDate", Date.valueOf(toDate));
        String sql = """
                SELECT te.user_id,
                       COALESCE(SUM(te.minutes), 0) AS total_minutes,
                       COALESCE(SUM(CASE WHEN te.activity_type = 'CLASS' THEN te.minutes ELSE 0 END), 0) AS class_minutes,
                       COALESCE(SUM(CASE WHEN te.activity_type = 'CLASS' THEN 1 ELSE 0 END), 0) AS class_sessions
                  FROM timesheet_entry te
                 WHERE te.user_id IN (:userIds)
                   AND te.work_date >= :fromDate
                   AND te.work_date <= :toDate
                 GROUP BY te.user_id
                """;
        Map<String, TimesheetAgg> map = new HashMap<>();
        jdbc.query(sql, params, rs -> {
            map.put(rs.getString("user_id"),
                    new TimesheetAgg(
                            rs.getLong("total_minutes"),
                            rs.getLong("class_minutes"),
                            rs.getLong("class_sessions")));
        });
        return map;
    }

    private static boolean isUserLevelSort(Sort sort) {
        if (sort == null || sort.isUnsorted()) {
            return true;
        }
        for (Sort.Order order : sort) {
            if (!WORKLOAD_USER_SORT_COLUMNS.containsKey(order.getProperty())) {
                return false;
            }
        }
        return true;
    }

    private static void sortWorkloadRows(List<EngineerWorkloadResponse> rows, Sort sort) {
        Comparator<EngineerWorkloadResponse> comparator = null;
        for (Sort.Order order : sort) {
            Comparator<EngineerWorkloadResponse> fieldComp = switch (order.getProperty()) {
                case "fullName" -> Comparator.comparing(EngineerWorkloadResponse::fullName, String.CASE_INSENSITIVE_ORDER);
                case "designationCode" -> Comparator.comparing(EngineerWorkloadResponse::designationCode);
                case "capacityHours" -> Comparator.comparingInt(EngineerWorkloadResponse::capacityHours);
                case "plannedHoursWeek" -> Comparator.comparingInt(EngineerWorkloadResponse::plannedHoursWeek);
                case "actualHours" -> Comparator.comparingDouble(EngineerWorkloadResponse::actualHours);
                case "utilisationPercent" -> Comparator.comparingDouble(EngineerWorkloadResponse::utilisationPercent);
                case "activeProjectsCount" -> Comparator.comparingLong(EngineerWorkloadResponse::activeProjectsCount);
                case "openTasksCount" -> Comparator.comparingLong(EngineerWorkloadResponse::openTasksCount);
                default -> Comparator.comparing(EngineerWorkloadResponse::fullName, String.CASE_INSENSITIVE_ORDER);
            };
            if (order.isDescending()) {
                fieldComp = fieldComp.reversed();
            }
            comparator = comparator == null ? fieldComp : comparator.thenComparing(fieldComp);
        }
        if (comparator != null) {
            rows.sort(comparator);
        }
    }

    private static void appendUserScopeAndOrgFilters(
            StringBuilder sql,
            MapSqlParameterSource params,
            boolean orgWide,
            Set<String> visibleUserIds,
            String locationCode,
            String coeCode,
            Boolean outsideCoe) {
        if (!orgWide) {
            sql.append(" AND u.id IN (:visibleUserIds)");
            params.addValue("visibleUserIds", visibleUserIds);
        }
        if (locationCode != null && !locationCode.isBlank()) {
            String normLoc = locationCode.strip().toUpperCase(Locale.ROOT);
            if (AppConstants.NO_LOCATION_CODE.equals(normLoc)) {
                sql.append(" AND u.location_id IS NULL");
            } else if (!AppConstants.ALL_LOCATIONS_CODE.equals(normLoc)) {
                sql.append(" AND UPPER(l.code) = :locationCode");
                params.addValue("locationCode", normLoc);
            }
        }
        if (Boolean.TRUE.equals(outsideCoe)) {
            sql.append(" AND u.coe_lab_id IS NULL");
        } else if (Boolean.FALSE.equals(outsideCoe)) {
            sql.append(" AND u.coe_lab_id IS NOT NULL");
        }
        if (coeCode != null && !coeCode.isBlank()) {
            sql.append(" AND UPPER(c.code) = :coeCode");
            params.addValue("coeCode", coeCode.strip().toUpperCase(Locale.ROOT));
        }
    }

    private static String buildOrderBy(Sort sort, Map<String, String> allowedColumns, String defaultOrderBy) {
        if (sort == null || sort.isUnsorted()) {
            return defaultOrderBy;
        }
        List<String> clauses = new ArrayList<>();
        for (Sort.Order order : sort) {
            String column = allowedColumns.get(order.getProperty());
            if (column != null) {
                clauses.add(column + (order.isAscending() ? " ASC" : " DESC"));
            }
        }
        return clauses.isEmpty() ? defaultOrderBy : String.join(", ", clauses);
    }

    private record UserBaseRow(
            String id,
            String fullName,
            String email,
            String designationCode,
            String designationName,
            String locationName,
            String coeLabName,
            int capacityHours
    ) {
    }

    private record ProjectAgg(long activeProjectsCount, int plannedHoursWeek) {
        static final ProjectAgg EMPTY = new ProjectAgg(0L, 0);
    }

    private record TimesheetAgg(long totalMinutes, long classMinutes, long classSessions) {
        static final TimesheetAgg EMPTY = new TimesheetAgg(0L, 0L, 0L);
    }
}
