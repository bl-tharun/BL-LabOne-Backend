package com.bridgelabz.labone.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * Portable read/reference lookups and task sync for timesheet validation and display.
 */
public interface TimesheetReferenceRepository {

    boolean isLoggingDesignation(String designationCode);

    boolean isProjectAccessibleToUser(String projectId, String userId);

    Optional<TaskRef> findTaskById(String taskId);

    Map<String, String> findProjectNamesByIds(Collection<String> projectIds);

    Map<String, String> findTaskTitlesByIds(Collection<String> taskIds);

    void insertDraftDayIfAbsent(String dayId, String userId, LocalDate workDate);

    Optional<TaskStatusChange> syncTaskStatusFromEntry(
            String taskId, String workStatus, String description, String changedByUserId);

    record TaskRef(String id, String projectId, String assigneeId, String status) {
    }

    record TaskStatusChange(
            String taskId,
            String taskTitle,
            String oldStatus,
            String newStatus,
            String oldBlockedReason,
            String newBlockedReason,
            int oldVersion,
            int newVersion
    ) {
    }
}
