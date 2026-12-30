package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.TaskAssignmentRequest;
import com.bridgelabz.labone.dto.request.TaskRequest;
import com.bridgelabz.labone.dto.request.TaskStatusRequest;
import com.bridgelabz.labone.dto.request.TaskUpdateRequest;
import com.bridgelabz.labone.dto.response.TaskCandidateResponse;
import com.bridgelabz.labone.dto.response.TaskDetailResponse;
import com.bridgelabz.labone.dto.response.TaskResponse;
import com.bridgelabz.labone.service.TaskService;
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
 * Tasks and their status (TSK-01 to 06, 08, 10). Scope and permissions are checked in the service.
 */
@Tag(name = "Tasks", description = "Tasks of projects, their status and history")
@RestController
@RequestMapping(AppConstants.API)
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @Operation(summary = "Add a task to a project; it starts unassigned in To do")
    @PostMapping("/projects/{projectId}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse createTask(@PathVariable String projectId, @Valid @RequestBody TaskRequest request) {
        return taskService.createTask(projectId, request);
    }

    @Operation(summary = "List all tasks of a project, whoever they are assigned to",
            description = "Sorted by due date unless ?sort= is given; priority,desc puts HIGH first.")
    @GetMapping("/projects/{projectId}/tasks")
    public PagedModel<TaskResponse> getProjectTasks(
            @PathVariable String projectId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String assigneeId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "false") boolean overdue,
            @RequestParam(defaultValue = "false") boolean unassigned,
            @ParameterObject Pageable pageable) {
        return new PagedModel<>(taskService.getProjectTasks(
                projectId, q, assigneeId, status, overdue, unassigned, pageable));
    }

    @Operation(summary = "List tasks in scope; engineers get their own tasks",
            description = "Sorted by due date unless ?sort= is given; priority,desc puts HIGH first.")
    @GetMapping("/tasks")
    public PagedModel<TaskResponse> getAllTasks(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String projectId,
            @RequestParam(required = false) String assigneeId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "false") boolean overdue,
            @RequestParam(defaultValue = "false") boolean unassigned,
            @ParameterObject Pageable pageable) {
        return new PagedModel<>(taskService.getAllTasks(
                q, projectId, assigneeId, status, overdue, unassigned, pageable));
    }

    @Operation(summary = "Get a task with its logged hours and status history")
    @GetMapping("/tasks/{id}")
    public TaskDetailResponse getTaskById(@PathVariable String id) {
        return taskService.getTaskById(id);
    }

    @Operation(summary = "Update a task; 409 if it changed since the version sent")
    @PutMapping("/tasks/{id}")
    public TaskResponse updateTask(@PathVariable String id, @Valid @RequestBody TaskUpdateRequest request) {
        return taskService.updateTask(id, request);
    }

    @Operation(summary = "Delete a task; 409 once hours are logged on it")
    @DeleteMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTask(@PathVariable String id) {
        taskService.deleteTask(id);
    }

    @Operation(summary = "Change a task's status; BLOCKED needs a reason, DONE is for managers only")
    @PostMapping("/tasks/{id}/status")
    public TaskResponse updateStatus(@PathVariable String id, @Valid @RequestBody TaskStatusRequest request) {
        return taskService.updateStatus(id, request);
    }

    @Operation(summary = "List the people the task can be assigned to, best match first",
            description = "Ranked by matching skills, free hours, then project membership; ?sort= is ignored.")
    @GetMapping("/tasks/{id}/candidates")
    public PagedModel<TaskCandidateResponse> getCandidates(
            @PathVariable String id,
            @RequestParam(required = false) String q,
            @ParameterObject Pageable pageable) {
        return new PagedModel<>(taskService.getCandidates(id, q, pageable));
    }

    @Operation(summary = "Assign or reassign a task; a new assignee joins the project at 4 hours a week",
            description = "422 if the assignee is not ranked below the caller; 409 if the task changed since the version sent.")
    @PostMapping("/tasks/{id}/assignment")
    public TaskResponse assignTask(@PathVariable String id, @Valid @RequestBody TaskAssignmentRequest request) {
        return taskService.assignTask(id, request);
    }
}
