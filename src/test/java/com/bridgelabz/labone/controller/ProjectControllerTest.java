package com.bridgelabz.labone.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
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

import com.bridgelabz.labone.dto.response.ProjectMemberResponse;
import com.bridgelabz.labone.dto.response.ProjectResponse;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.GlobalExceptionHandler;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.service.ProjectService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ProjectControllerTest {

    private static final String VALID_PROJECT = """
            {"name":"SupportIQ","leadId":"lead-1","startDate":"2026-12-01","endDate":"2027-03-31"}""";
    private static final String VALID_MEMBER = """
            {"userId":"user-1","role":"Developer","plannedHoursWeek":20}""";

    private final ProjectService service = mock(ProjectService.class);

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ProjectController(service))
            .setControllerAdvice(new GlobalExceptionHandler())
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .build();

    private final ProjectMemberResponse member = new ProjectMemberResponse(
            "user-1", "Mina Member", "SE", null, "Developer", 20, false, null);
    private final ProjectResponse project = new ProjectResponse(
            "project-1", "SupportIQ", "INTERNAL", null, null, "lead-1", "Lena Lead", "PLANNING",
            LocalDate.of(2026, 12, 1), LocalDate.of(2027, 3, 31), null, 20, List.of(member), "ceo-1", null, null, 0);

    @Test
    void list_passesFiltersAndReturnsAPage() throws Exception {
        when(service.getAllProjects(eq("iq"), eq("lab-1"), eq("ACTIVE"), any()))
                .thenReturn(new PageImpl<>(List.of(project), PageRequest.of(0, 2), 1));

        mvc.perform(get("/api/v1/projects").param("q", "iq").param("coeLabId", "lab-1").param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("SupportIQ"))
                .andExpect(jsonPath("$.content[0].members[0].plannedHoursWeek").value(20))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void create_valid_returns201() throws Exception {
        when(service.createProject(any())).thenReturn(project);

        mvc.perform(post("/api/v1/projects").contentType(MediaType.APPLICATION_JSON).content(VALID_PROJECT))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("project-1"))
                .andExpect(jsonPath("$.startDate").value("2026-12-01"));
    }

    @Test
    void create_invalidFields_returns400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/v1/projects").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" \",\"type\":\"OTHER\",\"status\":\"DONE\",\"leadPlannedHoursWeek\":41}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder(
                        "name", "type", "status", "leadPlannedHoursWeek", "leadId", "startDate", "endDate")));
        verifyNoInteractions(service);
    }

    @Test
    void create_errorsFromService_keepTheirStatus() throws Exception {
        when(service.createProject(any()))
                .thenThrow(new ConflictException("Project name already exists"))
                .thenThrow(new BusinessRuleException("Project lead must be ACTIVE"))
                .thenThrow(new AccessDeniedException("Missing permission"));

        mvc.perform(post("/api/v1/projects").contentType(MediaType.APPLICATION_JSON).content(VALID_PROJECT))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/projects").contentType(MediaType.APPLICATION_JSON).content(VALID_PROJECT))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post("/api/v1/projects").contentType(MediaType.APPLICATION_JSON).content(VALID_PROJECT))
                .andExpect(status().isForbidden());
    }

    @Test
    void getById_missing_returns404() throws Exception {
        when(service.getProjectById("nope")).thenThrow(new ResourceNotFoundException("Project", "nope"));

        mvc.perform(get("/api/v1/projects/nope")).andExpect(status().isNotFound());
    }

    @Test
    void update_valid_returns200() throws Exception {
        when(service.updateProject(eq("project-1"), any())).thenReturn(project);

        mvc.perform(put("/api/v1/projects/project-1").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_PROJECT.replace("{", "{\"version\":0,")))
                .andExpect(status().isOk());
    }

    @Test
    void update_withoutVersion_returns400() throws Exception {
        mvc.perform(put("/api/v1/projects/project-1").contentType(MediaType.APPLICATION_JSON).content(VALID_PROJECT))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("version")));
        verifyNoInteractions(service);
    }

    @Test
    void delete_returns204_orConflictWhenInUse() throws Exception {
        mvc.perform(delete("/api/v1/projects/project-1")).andExpect(status().isNoContent());
        verify(service).deleteProject("project-1");

        doThrow(new ConflictException("Cannot delete project: it has tasks")).when(service).deleteProject("used");
        mvc.perform(delete("/api/v1/projects/used")).andExpect(status().isConflict());
    }

    @Test
    void addMember_valid_returns201() throws Exception {
        when(service.addMember(eq("project-1"), any())).thenReturn(member);

        mvc.perform(post("/api/v1/projects/project-1/members").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_MEMBER))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("Developer"));
    }

    @Test
    void addMember_missingFields_returns400() throws Exception {
        mvc.perform(post("/api/v1/projects/project-1/members").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("userId", "role", "plannedHoursWeek")));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 41})
    void updateMember_hoursOutsideLimits_returns400(int hours) throws Exception {
        mvc.perform(put("/api/v1/projects/project-1/members/user-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"Developer\",\"plannedHoursWeek\":" + hours + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("plannedHoursWeek"));
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 40})
    void updateMember_hoursAtLimits_returns200(int hours) throws Exception {
        when(service.updateMember(eq("project-1"), eq("user-1"), any())).thenReturn(member);

        mvc.perform(put("/api/v1/projects/project-1/members/user-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"Developer\",\"plannedHoursWeek\":" + hours + "}"))
                .andExpect(status().isOk());
    }

    @Test
    void removeMember_returns204() throws Exception {
        mvc.perform(delete("/api/v1/projects/project-1/members/user-1")).andExpect(status().isNoContent());
        verify(service).removeMember("project-1", "user-1");
    }
}
