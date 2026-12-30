package com.bridgelabz.labone.dashboard.laboverview;

import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardRepository.CoeLabHeader;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardRepository.ProjectAllocation;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardRepository.ScopedEngineerRow;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardRepository.TaskSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JdbcCoeHeadDashboardRepositoryTest {

    @Mock
    NamedParameterJdbcTemplate jdbc;

    private JdbcCoeHeadDashboardRepository repository;

    @BeforeEach
    void setUp() {
        repository = new JdbcCoeHeadDashboardRepository(jdbc);
    }

    @Test
    @SuppressWarnings("unchecked")
    void findCoeLabById_mapsRowWhenFound() throws Exception {
        when(jdbc.query(anyString(), any(MapSqlParameterSource.class), any(RowMapper.class)))
                .thenAnswer(inv -> {
                    RowMapper<CoeLabHeader> mapper = inv.getArgument(2);
                    ResultSet rs = mock(ResultSet.class);
                    when(rs.getString("id")).thenReturn("coe-srm");
                    when(rs.getString("code")).thenReturn("SRM-COE");
                    when(rs.getString("name")).thenReturn("SRM CoE");
                    when(rs.getString("location_name")).thenReturn("Chennai");
                    return List.of(mapper.mapRow(rs, 0));
                });

        Optional<CoeLabHeader> result = repository.findCoeLabById("coe-srm");

        assertThat(result).isPresent();
        assertThat(result.get().coeLabCode()).isEqualTo("SRM-COE");
        assertThat(result.get().locationName()).isEqualTo("Chennai");
    }

    @Test
    @SuppressWarnings("unchecked")
    void findScopedEngineersInCoeLab_ordersByRankDescFullNameAscAndUsesPortableSql() {
        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        when(jdbc.query(sqlCaptor.capture(), any(MapSqlParameterSource.class), any(RowMapper.class)))
                .thenAnswer(inv -> {
                    RowMapper<ScopedEngineerRow> mapper = inv.getArgument(2);
                    ResultSet rs = mock(ResultSet.class);
                    when(rs.getString("id")).thenReturn("eng-1");
                    when(rs.getString("full_name")).thenReturn("Asha");
                    when(rs.getString("designation_code")).thenReturn("SE");
                    when(rs.getString("designation_name")).thenReturn("Software Engineer");
                    when(rs.getString("location_name")).thenReturn("Chennai");
                    when(rs.getInt("capacity_hours")).thenReturn(40);
                    return List.of(mapper.mapRow(rs, 0));
                });

        List<ScopedEngineerRow> rows = repository.findScopedEngineersInCoeLab("coe-srm");

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).fullName()).isEqualTo("Asha");
        assertThat(sqlCaptor.getValue())
                .contains("d.logs_time = true")
                .contains("ORDER BY d.nrank DESC, u.full_name ASC");
    }

    @Test
    void findNonCompletedProjectAllocationsByUserIds_handlesEmptyAndMapsResults() throws Exception {
        assertThat(repository.findNonCompletedProjectAllocationsByUserIds(List.of())).isEmpty();
        verifyNoInteractions(jdbc);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        doAnswer(inv -> {
            RowCallbackHandler handler = inv.getArgument(2);
            ResultSet rs = mock(ResultSet.class);
            when(rs.getString("user_id")).thenReturn("eng-1");
            when(rs.getInt("planned_hours_week")).thenReturn(24);
            when(rs.getLong("projects_count")).thenReturn(2L);
            handler.processRow(rs);
            return null;
        }).when(jdbc).query(sqlCaptor.capture(), any(MapSqlParameterSource.class), any(RowCallbackHandler.class));

        Map<String, ProjectAllocation> allocations =
                repository.findNonCompletedProjectAllocationsByUserIds(List.of("eng-1"));

        assertThat(allocations.get("eng-1")).isEqualTo(new ProjectAllocation(24, 2L));
        assertThat(sqlCaptor.getValue()).contains("p.status <> :completedStatus");
    }

    @Test
    void findOpenTaskCountsByUserIds_handlesEmptyAndMapsResults() throws Exception {
        assertThat(repository.findOpenTaskCountsByUserIds(List.of())).isEmpty();

        doAnswer(inv -> {
            RowCallbackHandler handler = inv.getArgument(2);
            ResultSet rs = mock(ResultSet.class);
            when(rs.getString("user_id")).thenReturn("eng-1");
            when(rs.getLong("open_tasks_count")).thenReturn(4L);
            handler.processRow(rs);
            return null;
        }).when(jdbc).query(anyString(), any(MapSqlParameterSource.class), any(RowCallbackHandler.class));

        Map<String, Long> counts = repository.findOpenTaskCountsByUserIds(List.of("eng-1"));
        assertThat(counts.get("eng-1")).isEqualTo(4L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void findLabTaskSummary_usesPortableCaseWhenForBothPopulatedAndEmptyEngineers() throws Exception {
        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        when(jdbc.query(sqlCaptor.capture(), any(MapSqlParameterSource.class), any(RowMapper.class)))
                .thenAnswer(inv -> {
                    RowMapper<TaskSummary> mapper = inv.getArgument(2);
                    ResultSet rs = mock(ResultSet.class);
                    when(rs.getLong("open_tasks_count")).thenReturn(7L);
                    when(rs.getLong("overdue_tasks_count")).thenReturn(2L);
                    return List.of(mapper.mapRow(rs, 0));
                });

        TaskSummary summary = repository.findLabTaskSummary("coe-srm", List.of("eng-1"), LocalDate.of(2026, 11, 28));
        assertThat(summary).isEqualTo(new TaskSummary(7L, 2L));
        assertThat(sqlCaptor.getValue())
                .contains("COALESCE(SUM(CASE WHEN t.due_date < :today THEN 1 ELSE 0 END), 0)")
                .doesNotContain("FILTER")
                .doesNotContain("IFNULL");

        TaskSummary emptyEngSummary = repository.findLabTaskSummary("coe-srm", List.of(), LocalDate.of(2026, 11, 28));
        assertThat(emptyEngSummary).isEqualTo(new TaskSummary(7L, 2L));
    }

    @Test
    void countDailyLogsClosed_handlesEmptyAndMapsCount() {
        assertThat(repository.countDailyLogsClosed(List.of(), LocalDate.of(2026, 11, 28))).isZero();
        verifyNoInteractions(jdbc);

        when(jdbc.queryForObject(anyString(), any(MapSqlParameterSource.class), eq(Long.class)))
                .thenReturn(3L);

        long count = repository.countDailyLogsClosed(List.of("eng-1", "eng-2", "eng-3"), LocalDate.of(2026, 11, 28));
        assertThat(count).isEqualTo(3L);
        verify(jdbc).queryForObject(anyString(), any(MapSqlParameterSource.class), eq(Long.class));
    }
}
