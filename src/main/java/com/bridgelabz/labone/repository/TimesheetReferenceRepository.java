package com.bridgelabz.labone.repository;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * Portable read/reference lookups (designation, project, task) for timesheet validation and display.
 */
public interface TimesheetReferenceRepository {

    boolean isLoggingDesignation(String designationCode);

    boolean existsProjectById(String projectId);

    Optional<TaskRef> findTaskById(String taskId);

    Map<String, String> findProjectNamesByIds(Collection<String> projectIds);

    Map<String, String> findTaskTitlesByIds(Collection<String> taskIds);

    void syncTaskStatusFromEntry(String taskId, String workStatus, String description, String changedByUserId);

    record TaskRef(String id, String projectId, String status) {
    }
}
