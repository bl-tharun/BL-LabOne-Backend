package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.TaskAssignmentRequest;
import com.bridgelabz.labone.dto.request.TaskRequest;
import com.bridgelabz.labone.dto.request.TaskStatusRequest;
import com.bridgelabz.labone.dto.request.TaskUpdateRequest;
import com.bridgelabz.labone.dto.response.TaskCandidateResponse;
import com.bridgelabz.labone.dto.response.TaskDetailResponse;
import com.bridgelabz.labone.dto.response.TaskResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Tasks and their status (TSK-01, 03, 06, 08, 10). A task the caller can't see is a 404; changing one they can see but
 * not manage is a 403. Everyone who can see a project can see all its tasks.
 */
public interface TaskService {

    /** Adds an unassigned task in To do to the project. */
    TaskResponse createTask(String projectId, TaskRequest request);

    /**
     * One page of the tasks in the caller's scope; engineers get their own tasks. Every filter is optional.
     *
     * @param q          matches the title, project or assignee name
     * @param overdue    true: only open tasks due before today in IST
     * @param unassigned true: only open tasks without an assignee
     */
    Page<TaskResponse> getAllTasks(String q, String projectId, String assigneeId, String status,
                                   boolean overdue, boolean unassigned, Pageable pageable);

    /** One page of all the tasks of a project the caller can see, whoever they are assigned to. */
    Page<TaskResponse> getProjectTasks(String projectId, String q, String assigneeId, String status,
                                       boolean overdue, boolean unassigned, Pageable pageable);

    /** The task with its status history. */
    TaskDetailResponse getTaskById(String id);

    /** Updates the task's own fields; 409 if it changed since the version sent. */
    TaskResponse updateTask(String id, TaskUpdateRequest request);

    /** Deletes the task and its history; 409 once hours are logged on it. */
    void deleteTask(String id);

    /**
     * Moves the task between To do, In progress, Blocked (needs a reason) and In review. Those who
     * may review tasks can also set any open task to Done; 403 for everyone else. Returning a task from In review
     * belongs to the review (TSK-07), and a Done task stays Done: 422.
     */
    TaskResponse updateStatus(String id, TaskStatusRequest request);

    /**
     * One page of the people the caller may assign the task to, best match first: skills, free hours, project
     * membership (TSK-04). q (optional) matches the name or email.
     */
    Page<TaskCandidateResponse> getCandidates(String id, String q, Pageable pageable);

    /**
     * Assigns or reassigns the task and sets its dates and priority (TSK-02); its status stays. The assignee, and on a
     * reassignment the current one too, must be in the caller's scope and ranked below the caller. A new assignee who
     * isn't a project member becomes one (TSK-05). 409 if the task changed since the version sent.
     */
    TaskResponse assignTask(String id, TaskAssignmentRequest request);
}
