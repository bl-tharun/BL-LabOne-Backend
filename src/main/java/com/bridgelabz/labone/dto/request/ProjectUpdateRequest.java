package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * Request payload for updating a project (PRJ-01): the project, plus the version the caller last read.
 */
public class ProjectUpdateRequest extends ProjectRequest {

    @NotNull(message = "Version is required")
    private Integer version;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
