package com.bridgelabz.labone.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.labone.dto.request.TaskAssignmentRequest;
import com.bridgelabz.labone.dto.request.TaskStatusRequest;
import com.bridgelabz.labone.dto.response.TaskCandidateResponse;
import com.bridgelabz.labone.dto.response.TaskDetailResponse;
import com.bridgelabz.labone.dto.response.TaskHistoryResponse;
import com.bridgelabz.labone.dto.response.TaskResponse;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.GlobalExceptionHandler;
import com.bridgelabz.labone.service.TaskService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class TaskControllerTest {

    private static final String VALID = """
            {"title":"Build login","dueDate":"2026-12-31"}""";

    private final TaskService service = mock(TaskService.class);

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new TaskController(service))
            .setControllerAdvice(new GlobalExceptionHandler())
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .build();

    private final TaskResponse task = new TaskResponse("task-1", "project-1", "SupportIQ", "Build login", null,
            List.of("Java"), null, null, null, null, null, "TODO", null, "MEDIUM", null, LocalDate.of(2026, 12, 31),
            null, new BigDecimal("4.0"), 1.5, false, "lead-1", null, null, 0);

    @Test
    void lists_passTheFilters() throws Exception {
        PageImpl<TaskResponse> page = new PageImpl<>(List.of(task), PageRequest.of(0, 25), 1);
        when(service.getAllTasks(eq("login"), eq("project-1"), eq("user-1"), eq("TODO"), eq(true), eq(false), any()))
                .thenReturn(page);
        when(service.getProjectTasks(eq("project-1"), any(), any(), any(), eq(false), eq(true), any()))
                .thenReturn(page);

        mvc.perform(get("/api/v1/tasks").param("q", "login").param("projectId", "project-1")
                        .param("assigneeId", "user-1").param("status", "TODO").param("overdue", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].loggedHours").value(1.5))
                .andExpect(jsonPath("$.page.totalElements").value(1));
        mvc.perform(get("/api/v1/projects/project-1/tasks").param("unassigned", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].skills[0]").value("Java"));
    }

    @Test
    void create_returns201() throws Exception {
        when(service.createTask(eq("project-1"), any())).thenReturn(task);

        mvc.perform(json(post("/api/v1/projects/project-1/tasks"), VALID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueDate").value("2026-12-31"));
    }

    @Test
    void create_invalidFields_returns400WithFieldErrors() throws Exception {
        mvc.perform(json(post("/api/v1/projects/project-1/tasks"),
                        "{\"title\":\"  ab \",\"priority\":\"URGENT\",\"estimateHours\":501}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field",
                        containsInAnyOrder("title", "priority", "estimateHours", "dueDate")));
        verifyNoInteractions(service);
    }

    @Test
    void update_needsAVersion() throws Exception {
        when(service.updateTask(eq("task-1"), any())).thenReturn(task);

        mvc.perform(json(put("/api/v1/tasks/task-1"), VALID))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("version")));
        mvc.perform(json(put("/api/v1/tasks/task-1"), VALID.replace("{", "{\"version\":0,")))
                .andExpect(status().isOk());
    }

    @Test
    void getById_returnsTheTaskWithHistory() throws Exception {
        when(service.getTaskById("task-1")).thenReturn(new TaskDetailResponse(task, List.of(
                new TaskHistoryResponse(null, "TODO", "MANUAL", null, "lead-1", "Lena Lead", null))));

        mvc.perform(get("/api/v1/tasks/task-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.task.title").value("Build login"))
                .andExpect(jsonPath("$.history[0].toStatus").value("TODO"));
    }

    @Test
    void delete_returns204() throws Exception {
        mvc.perform(delete("/api/v1/tasks/task-1")).andExpect(status().isNoContent());
        verify(service).deleteTask("task-1");
    }

    @Test
    void status_validatesTheValue_andKeepsTheServiceError() throws Exception {
        mvc.perform(json(post("/api/v1/tasks/task-1/status"), "{\"status\":\"STARTED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("status"));
        verifyNoInteractions(service);

        when(service.updateStatus("task-1", new TaskStatusRequest("BLOCKED", null)))
                .thenThrow(new BusinessRuleException("A reason is required to block a task"));
        mvc.perform(json(post("/api/v1/tasks/task-1/status"), "{\"status\":\"BLOCKED\"}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void assignment_passesTheRequest_andValidatesIt() throws Exception {
        when(service.assignTask("task-1", new TaskAssignmentRequest(
                "user-1", LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 31), "HIGH", 2))).thenReturn(task);

        mvc.perform(json(post("/api/v1/tasks/task-1/assignment"), """
                        {"assigneeId":"user-1","startDate":"2026-12-28","dueDate":"2026-12-31","priority":"HIGH","version":2}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("task-1"));
        mvc.perform(json(post("/api/v1/tasks/task-1/assignment"), "{\"assigneeId\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field",
                        containsInAnyOrder("assigneeId", "startDate", "dueDate", "priority", "version")));
    }

    @Test
    void candidates_arePaged() throws Exception {
        when(service.getCandidates(eq("task-1"), eq("esha"), any())).thenReturn(new PageImpl<>(
                List.of(new TaskCandidateResponse("user-1", "Esha Engineer", "SE", "Software Engineer",
                        List.of("Java"), 40, 12, 28, true, 2)), PageRequest.of(0, 25), 1));

        mvc.perform(get("/api/v1/tasks/task-1/candidates").param("q", "esha"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].freeHours").value(28))
                .andExpect(jsonPath("$.content[0].projectMember").value(true))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
