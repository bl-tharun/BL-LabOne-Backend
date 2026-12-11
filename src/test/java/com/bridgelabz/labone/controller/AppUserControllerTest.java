package com.bridgelabz.labone.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.GlobalExceptionHandler;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.service.AppUserService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AppUserControllerTest {

    private final AppUserService service = mock(AppUserService.class);

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AppUserController(service))
            .setControllerAdvice(new GlobalExceptionHandler())
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .build();

    private AppUserResponse sampleUser() {
        AppUserResponse response = new AppUserResponse();
        response.setId("user-1");
        response.setEmail("dev@bridgelabz.com");
        response.setFullName("Dev User");
        response.setDesignationCode("SE");
        response.setStatus("ACTIVE");
        return response;
    }

    @Test
    void listUsers_passesFiltersAndPageableToService() throws Exception {
        when(service.getAllAppUsers(eq("dev"), eq("loc-1"), eq("coe-1"), eq("SE"), eq("ACTIVE"), eq("Java"), any()))
                .thenReturn(new PageImpl<>(List.of(sampleUser()), PageRequest.of(0, 10), 1));

        mvc.perform(get("/api/v1/users")
                        .param("q", "dev")
                        .param("locationId", "loc-1")
                        .param("coeLabId", "coe-1")
                        .param("designationCode", "SE")
                        .param("status", "ACTIVE")
                        .param("skill", "Java")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "fullName,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("dev@bridgelabz.com"))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(service).getAllAppUsers(eq("dev"), eq("loc-1"), eq("coe-1"), eq("SE"), eq("ACTIVE"), eq("Java"),
                pageable.capture());
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by("fullName").ascending());
    }

    @Test
    void getUserById_found_returns200() throws Exception {
        when(service.getAppUserById("user-1")).thenReturn(sampleUser());

        mvc.perform(get("/api/v1/users/user-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("user-1"));
    }

    @Test
    void getUserById_missing_returns404() throws Exception {
        when(service.getAppUserById("missing")).thenThrow(new ResourceNotFoundException("User", "missing"));

        mvc.perform(get("/api/v1/users/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void createUser_valid_returns201() throws Exception {
        when(service.createAppUser(any())).thenReturn(sampleUser());

        mvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"dev@bridgelabz.com\",\"fullName\":\"Dev User\",\"designationCode\":\"SE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("user-1"));
    }

    @Test
    void createUser_invalidPayload_returns400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"fullName\":\"\",\"designationCode\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                .andExpect(jsonPath("$.errors.length()").value(3));
    }

    @Test
    void createUser_duplicateEmail_returns409() throws Exception {
        when(service.createAppUser(any())).thenThrow(new ConflictException("Email already exists"));

        mvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"dev@bridgelabz.com\",\"fullName\":\"Dev User\",\"designationCode\":\"SE\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void createUser_invalidManagerRule_returns422() throws Exception {
        when(service.createAppUser(any()))
                .thenThrow(new BusinessRuleException("Manager must have a higher rank than the user"));

        mvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"dev@bridgelabz.com\",\"fullName\":\"Dev User\",\"designationCode\":\"SE\",\"managerId\":\"mgr-1\"}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void updateUser_valid_returns200() throws Exception {
        when(service.updateAppUser(eq("user-1"), any())).thenReturn(sampleUser());

        mvc.perform(put("/api/v1/users/user-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"dev@bridgelabz.com\",\"fullName\":\"Dev User\",\"designationCode\":\"SE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("user-1"));
    }

    @Test
    void updateUser_invalidPayload_returns400() throws Exception {
        mvc.perform(put("/api/v1/users/user-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\",\"fullName\":\"Dev User\",\"designationCode\":\"SE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("email"));
    }

    @Test
    void updateUser_missing_returns404() throws Exception {
        when(service.updateAppUser(eq("missing"), any()))
                .thenThrow(new ResourceNotFoundException("User", "missing"));

        mvc.perform(put("/api/v1/users/missing").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"dev@bridgelabz.com\",\"fullName\":\"Dev User\",\"designationCode\":\"SE\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateStatus_valid_returns200() throws Exception {
        AppUserResponse inactive = sampleUser();
        inactive.setStatus("INACTIVE");
        when(service.updateStatus("user-1", "INACTIVE")).thenReturn(inactive);

        mvc.perform(patch("/api/v1/users/user-1/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test
    void updateStatus_invalidValue_returns400() throws Exception {
        mvc.perform(patch("/api/v1/users/user-1/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DELETED\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateSkills_valid_returns200() throws Exception {
        when(service.updateSkills(eq("user-1"), any())).thenReturn(sampleUser());

        mvc.perform(put("/api/v1/users/user-1/skills").contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"skillName\":\"Java\",\"level\":4}]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("user-1"));
    }

    @Test
    void deleteUser_valid_returns204() throws Exception {
        mvc.perform(delete("/api/v1/users/user-1"))
                .andExpect(status().isNoContent());

        verify(service).deleteAppUser("user-1");
    }

    @Test
    void deleteUser_inUse_returns409() throws Exception {
        doThrow(new ConflictException("Cannot delete: user has direct reports"))
                .when(service).deleteAppUser("user-1");

        mvc.perform(delete("/api/v1/users/user-1"))
                .andExpect(status().isConflict());
    }
}
