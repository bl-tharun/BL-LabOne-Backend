
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.ProjectRequest;
import com.bridgelabz.labone.dto.response.ProjectResponse;
import com.bridgelabz.labone.response.APIResponse;
import com.bridgelabz.labone.service.ProjectService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(AppConstants.PROJECT_API)
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    // Create Project
    @PostMapping
    public ResponseEntity<APIResponse<ProjectResponse>> createProject(
            @Valid @RequestBody ProjectRequest request) {

        ProjectResponse response = projectService.createProject(request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(APIResponse.created(
                        "Project created successfully",
                        response
                ));
    }

    // Get Project By ID
    @GetMapping("/{id}")
    public ResponseEntity<APIResponse<ProjectResponse>> getProjectById(
            @PathVariable String id) {

        ProjectResponse response = projectService.getProjectById(id);

        return ResponseEntity.ok(
                APIResponse.ok(
                        "Project retrieved successfully",
                        response
                )
        );
    }

    // Get All Projects
    @GetMapping
    public ResponseEntity<APIResponse<List<ProjectResponse>>> getAllProjects() {

        List<ProjectResponse> response = projectService.getAllProjects();

        return ResponseEntity.ok(
                APIResponse.ok(
                        "Projects retrieved successfully",
                        response
                )
        );
    }

    // Update Project
    @PutMapping("/{id}")
    public ResponseEntity<APIResponse<ProjectResponse>> updateProject(
            @PathVariable String id,
            @Valid @RequestBody ProjectRequest request) {

        ProjectResponse response =
                projectService.updateProject(id, request);

        return ResponseEntity.ok(
                APIResponse.ok(
                        "Project updated successfully",
                        response
                )
        );
    }

    // Delete Project
    @DeleteMapping("/{id}")
    public ResponseEntity<APIResponse<Void>> deleteProject(
            @PathVariable String id) {

        projectService.deleteProject(id);

        return ResponseEntity.ok(
                APIResponse.success(
                        HttpStatus.OK.value(),
                        "Project deleted successfully"
                )
        );
    }
}
