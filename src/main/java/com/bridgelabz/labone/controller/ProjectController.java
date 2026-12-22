package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.ProjectMemberRequest;
import com.bridgelabz.labone.dto.request.ProjectMemberUpdateRequest;
import com.bridgelabz.labone.dto.request.ProjectRequest;
import com.bridgelabz.labone.dto.request.ProjectUpdateRequest;
import com.bridgelabz.labone.dto.response.ProjectDetailResponse;
import com.bridgelabz.labone.dto.response.ProjectMemberResponse;
import com.bridgelabz.labone.dto.response.ProjectResponse;
import com.bridgelabz.labone.service.ProjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Projects, members and project KPIs (PRJ-01 to PRJ-04). Scope and permissions are checked in the service.
 */
@Tag(name = "Projects", description = "Projects, their members and KPIs")
@RestController
@RequestMapping(AppConstants.PROJECT_API)
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @Operation(summary = "Create a project; its lead becomes a member")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectResponse createProject(@Valid @RequestBody ProjectRequest request) {
        return projectService.createProject(request);
    }

    @Operation(summary = "List projects in scope, with search by project, CoE lab, lead or member name")
    @GetMapping
    public PagedModel<ProjectResponse> getAllProjects(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String coeLabId,
            @RequestParam(required = false) String status,
            @ParameterObject Pageable pageable) {
        return new PagedModel<>(projectService.getAllProjects(q, coeLabId, status, pageable));
    }

    @Operation(summary = "Get a project with its KPIs and the team's hours this week")
    @GetMapping("/{id}")
    public ProjectDetailResponse getProjectById(@PathVariable String id) {
        return projectService.getProjectById(id);
    }

    @Operation(summary = "Update a project; 409 if it changed since the version sent")
    @PutMapping("/{id}")
    public ProjectResponse updateProject(
            @PathVariable String id, @Valid @RequestBody ProjectUpdateRequest request) {
        return projectService.updateProject(id, request);
    }

    @Operation(summary = "Delete a project; 409 once it has tasks or logged hours")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProject(@PathVariable String id) {
        projectService.deleteProject(id);
    }

    @Operation(summary = "Add a member with role and planned hours a week")
    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectMemberResponse addMember(
            @PathVariable String id, @Valid @RequestBody ProjectMemberRequest request) {
        return projectService.addMember(id, request);
    }

    @Operation(summary = "Change a member's role and planned hours a week")
    @PutMapping("/{id}/members/{userId}")
    public ProjectMemberResponse updateMember(
            @PathVariable String id, @PathVariable String userId,
            @Valid @RequestBody ProjectMemberUpdateRequest request) {
        return projectService.updateMember(id, userId, request);
    }

    @Operation(summary = "Remove a member; 409 while they have open tasks on the project")
    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable String id, @PathVariable String userId) {
        projectService.removeMember(id, userId);
    }
}
