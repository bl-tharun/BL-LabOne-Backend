package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * Request payload for updating a task (TSK-01): the task, plus the version the caller last read.
 */
public class TaskUpdateRequest extends TaskRequest {

    @NotNull(message = "Version is required")
    private Integer version;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
