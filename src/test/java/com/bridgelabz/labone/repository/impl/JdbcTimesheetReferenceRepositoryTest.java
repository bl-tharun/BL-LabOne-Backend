package com.bridgelabz.labone.repository.impl;

import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.repository.TimesheetReferenceRepository.TaskRef;
import com.bridgelabz.labone.repository.TimesheetReferenceRepository.TaskStatusChange;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JdbcTimesheetReferenceRepositoryTest {

    @Mock
    NamedParameterJdbcTemplate jdbc;

    private JdbcTimesheetReferenceRepository repository;

    @BeforeEach
    void setUp() {
        repository = new JdbcTimesheetReferenceRepository(jdbc);
    }

    @Test
    @SuppressWarnings("unchecked")
    void isLoggingDesignation_handlesNullBlankMissingFalseAndTrue() {
        assertThat(repository.isLoggingDesignation(null)).isFalse();
        assertThat(repository.isLoggingDesignation("  ")).isFalse();

        when(jdbc.query(anyString(), any(MapSqlParameterSource.class), any(RowMapper.class)))
                .thenReturn(List.of())
                .thenReturn(List.of(false))
                .thenReturn(List.of(true));

        assertThat(repository.isLoggingDesignation("UNKNOWN")).isFalse();
        assertThat(repository.isLoggingDesignation("CEO")).isFalse();
        assertThat(repository.isLoggingDesignation("SE")).isTrue();
    }

    @Test
    void isProjectAccessibleToUser_handlesCountsAndNull() {
        when(jdbc.queryForObject(anyString(), any(MapSqlParameterSource.class), eq(Integer.class)))
                .thenReturn(1, 0, null);

        assertThat(repository.isProjectAccessibleToUser("p-1", "u-1")).isTrue();
        assertThat(repository.isProjectAccessibleToUser("p-1", "u-2")).isFalse();
        assertThat(repository.isProjectAccessibleToUser("p-1", "u-3")).isFalse();
    }

    @Test
    @SuppressWarnings("unchecked")
    void findTaskById_mapsRowWhenPresent() throws Exception {
        when(jdbc.query(anyString(), any(MapSqlParameterSource.class), any(RowMapper.class)))
                .thenAnswer(inv -> {
                    RowMapper<TaskRef> mapper = inv.getArgument(2);
                    ResultSet rs = mock(ResultSet.class);
                    when(rs.getString("id")).thenReturn("t-1");
                    when(rs.getString("project_id")).thenReturn("p-1");
                    when(rs.getString("assignee_id")).thenReturn("u-1");
                    when(rs.getString("status")).thenReturn("TODO");
                    return List.of(mapper.mapRow(rs, 0));
                })
                .thenReturn(List.of());

        Optional<TaskRef> found = repository.findTaskById("t-1");
        assertThat(found).contains(new TaskRef("t-1", "p-1", "u-1", "TODO"));
        assertThat(repository.findTaskById("missing")).isEmpty();
    }

    @Test
    void lookupMaps_handleEmptyAndPopulatedCollections() throws Exception {
        assertThat(repository.findProjectNamesByIds(null)).isEmpty();
        assertThat(repository.findProjectNamesByIds(List.of())).isEmpty();
        assertThat(repository.findTaskTitlesByIds(null)).isEmpty();
        assertThat(repository.findTaskTitlesByIds(List.of())).isEmpty();

        doAnswer(inv -> {
            RowCallbackHandler rch = inv.getArgument(2);
            ResultSet rs = mock(ResultSet.class);
            when(rs.getString("id")).thenReturn("p-1");
            when(rs.getString("name")).thenReturn("LabOne");
            rch.processRow(rs);
            return null;
        }).when(jdbc).query(eq("SELECT id, name FROM project WHERE id IN (:ids)"),
                any(MapSqlParameterSource.class), any(RowCallbackHandler.class));

        doAnswer(inv -> {
            RowCallbackHandler rch = inv.getArgument(2);
            ResultSet rs = mock(ResultSet.class);
            when(rs.getString("id")).thenReturn("t-1");
            when(rs.getString("title")).thenReturn("API");
            rch.processRow(rs);
            return null;
        }).when(jdbc).query(eq("SELECT id, title FROM task WHERE id IN (:ids)"),
                any(MapSqlParameterSource.class), any(RowCallbackHandler.class));

        assertThat(repository.findProjectNamesByIds(List.of("p-1"))).isEqualTo(Map.of("p-1", "LabOne"));
        assertThat(repository.findTaskTitlesByIds(List.of("t-1"))).isEqualTo(Map.of("t-1", "API"));
    }

    @Test
    void insertDraftDayIfAbsent_usesPortableAnsiSql() {
        LocalDate date = LocalDate.of(2026, 12, 24);
        repository.insertDraftDayIfAbsent("d-1", "u-1", date);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<MapSqlParameterSource> paramCaptor = ArgumentCaptor.forClass(MapSqlParameterSource.class);
        verify(jdbc).update(sqlCaptor.capture(), paramCaptor.capture());

        String sql = sqlCaptor.getValue();
        assertThat(sql).contains("INSERT INTO timesheet_day");
        assertThat(sql).doesNotContainIgnoringCase("ON DUPLICATE KEY");
        assertThat(sql).doesNotContainIgnoringCase("ON CONFLICT");
        assertThat(paramCaptor.getValue().getValue("id")).isEqualTo("d-1");
        assertThat(paramCaptor.getValue().getValue("userId")).isEqualTo("u-1");
    }

    @Test
    void syncTaskStatusFromEntry_handlesNullMissingAndNonAssignee() {
        assertThat(repository.syncTaskStatusFromEntry(null, "IN_PROGRESS", "Work", "u-1")).isEmpty();
        assertThat(repository.syncTaskStatusFromEntry("t-1", null, "Work", "u-1")).isEmpty();

        stubLockedTaskRow("t-1", "Task 1", "u-other", "TODO", null, 0);
        assertThatThrownBy(() -> repository.syncTaskStatusFromEntry("t-1", "BLOCKED", "Stuck", "u-1"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("assignee");
        verify(jdbc, never()).update(anyString(), any(MapSqlParameterSource.class));
    }

    @Test
    void syncTaskStatusFromEntry_appliesAllowedTransitionsAndWritesTimesheetHistory() {
        // TODO + IN_PROGRESS -> IN_PROGRESS
        stubLockedTaskRow("t-1", "Build API", "u-1", "TODO", null, 2);
        Optional<TaskStatusChange> started = repository.syncTaskStatusFromEntry(
                "t-1", "IN_PROGRESS", "Started coding", "u-1");
        assertThat(started).isPresent();
        assertThat(started.get().oldStatus()).isEqualTo("TODO");
        assertThat(started.get().newStatus()).isEqualTo("IN_PROGRESS");
        assertThat(started.get().newVersion()).isEqualTo(3);

        // IN_PROGRESS + BLOCKED -> BLOCKED with blocked_reason
        stubLockedTaskRow("t-1", "Build API", "u-1", "IN_PROGRESS", null, 3);
        Optional<TaskStatusChange> blocked = repository.syncTaskStatusFromEntry(
                "t-1", "BLOCKED", "Waiting for DB", "u-1");
        assertThat(blocked).isPresent();
        assertThat(blocked.get().newStatus()).isEqualTo("BLOCKED");
        assertThat(blocked.get().newBlockedReason()).isEqualTo("Waiting for DB");

        // BLOCKED + COMPLETED -> IN_REVIEW clearing blocked_reason
        stubLockedTaskRow("t-1", "Build API", "u-1", "BLOCKED", "Waiting for DB", 4);
        Optional<TaskStatusChange> reviewed = repository.syncTaskStatusFromEntry(
                "t-1", "COMPLETED", "Ready for review", "u-1");
        assertThat(reviewed).isPresent();
        assertThat(reviewed.get().newStatus()).isEqualTo("IN_REVIEW");
        assertThat(reviewed.get().newBlockedReason()).isNull();

        ArgumentCaptor<String> updateSql = ArgumentCaptor.forClass(String.class);
        verify(jdbc, org.mockito.Mockito.times(6)).update(updateSql.capture(), any(MapSqlParameterSource.class));
        assertThat(updateSql.getAllValues()).anyMatch(s -> s.contains("blocked_reason = NULL"));
        assertThat(updateSql.getAllValues()).anyMatch(s -> s.contains("'TIMESHEET'"));
    }

    @Test
    void syncTaskStatusFromEntry_skipsNoOpsAndProtectedStatuses() {
        for (String[] pair : new String[][]{
                {"IN_PROGRESS", "IN_PROGRESS"},
                {"BLOCKED", "BLOCKED"},
                {"IN_REVIEW", "COMPLETED"},
                {"IN_REVIEW", "BLOCKED"},
                {"DONE", "IN_PROGRESS"},
                {"DONE", "COMPLETED"},
                {"TODO", "UNKNOWN"}
        }) {
            stubLockedTaskRow("t-x", "Task", "u-1", pair[0], null, 1);
            assertThat(repository.syncTaskStatusFromEntry("t-x", pair[1], "Note", "u-1")).isEmpty();
        }
        verify(jdbc, never()).update(anyString(), any(MapSqlParameterSource.class));
    }

    @SuppressWarnings("unchecked")
    private void stubLockedTaskRow(
            String id, String title, String assigneeId, String status, String blockedReason, int version) {
        when(jdbc.query(
                eq("SELECT id, title, assignee_id, status, blocked_reason, version FROM task WHERE id = :id FOR UPDATE"),
                any(MapSqlParameterSource.class),
                any(RowMapper.class)))
                .thenAnswer(inv -> {
                    RowMapper<?> mapper = inv.getArgument(2);
                    ResultSet rs = mock(ResultSet.class);
                    when(rs.getString("id")).thenReturn(id);
                    when(rs.getString("title")).thenReturn(title);
                    when(rs.getString("assignee_id")).thenReturn(assigneeId);
                    when(rs.getString("status")).thenReturn(status);
                    when(rs.getString("blocked_reason")).thenReturn(blockedReason);
                    when(rs.getInt("version")).thenReturn(version);
                    return List.of(mapper.mapRow(rs, 0));
                });
    }
}
