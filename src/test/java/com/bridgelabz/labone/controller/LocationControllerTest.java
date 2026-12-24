package com.bridgelabz.labone.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.labone.dto.response.LocationResponse;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.GlobalExceptionHandler;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.service.LocationService;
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

import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** API contract (D-39): plain bodies, no wrapper; lists paged and searchable. Same shape for every controller. */
class LocationControllerTest {

    private final LocationService service = mock(LocationService.class);

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new LocationController(service))
            .setControllerAdvice(new GlobalExceptionHandler())
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .build();

    private final LocationResponse chennai =
            new LocationResponse("loc-1", "SRM-CoE", "Chennai", "COELAB", null, null);

    @Test
    void listIsAPageWithSearchAndSortPassedToTheService() throws Exception {
        when(service.getAllLocations(eq("chen"), any()))
                .thenReturn(new PageImpl<>(List.of(chennai), PageRequest.of(0, 2), 1));

        mvc.perform(get("/api/v1/locations").param("q", "chen").param("page", "0").param("size", "2")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Chennai"))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.data").doesNotExist());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(service).getAllLocations(eq("chen"), pageable.capture());
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by("name").ascending());
    }

    @Test
    void getReturnsThePlainResource() throws Exception {
        when(service.getLocationById("loc-1")).thenReturn(chennai);

        mvc.perform(get("/api/v1/locations/loc-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SRM-CoE"))
                .andExpect(jsonPath("$.statusCode").doesNotExist());
    }

    @Test
    void getMissingReturns404Problem() throws Exception {
        when(service.getLocationById("missing")).thenThrow(new ResourceNotFoundException("Location", "missing"));

        mvc.perform(get("/api/v1/locations/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void createIs201WithTheResource() throws Exception {
        when(service.createLocation(any())).thenReturn(chennai);

        mvc.perform(post("/api/v1/locations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-CoE\",\"name\":\"Chennai\",\"kind\":\"COELAB\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("loc-1"));
    }

    @Test
    void createWithBlankCodeAndNameReturns400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/v1/locations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\" \",\"name\":\"\",\"kind\":\"COELAB\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                .andExpect(jsonPath("$.errors.length()").value(2));
    }

    @Test
    void createDuplicateReturns409Problem() throws Exception {
        when(service.createLocation(any())).thenThrow(new ConflictException("Location code already exists"));

        mvc.perform(post("/api/v1/locations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-CoE\",\"name\":\"Chennai\",\"kind\":\"COELAB\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Location code already exists"));
    }

    @Test
    void updateReturns200WithUpdatedResource() throws Exception {
        when(service.updateLocation(eq("loc-1"), any())).thenReturn(chennai);

        mvc.perform(put("/api/v1/locations/loc-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"Chennai\",\"kind\":\"COELAB\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("loc-1"));
    }

    @Test
    void updateWithBlankCodeReturns400WithFieldErrors() throws Exception {
        mvc.perform(put("/api/v1/locations/loc-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"\",\"name\":\"Chennai\",\"kind\":\"COELAB\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("code"));
    }

    @Test
    void updateMissingReturns404Problem() throws Exception {
        when(service.updateLocation(eq("missing"), any()))
                .thenThrow(new ResourceNotFoundException("Location", "missing"));

        mvc.perform(put("/api/v1/locations/missing").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"Chennai\",\"kind\":\"COELAB\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateDuplicateReturns409Problem() throws Exception {
        when(service.updateLocation(eq("loc-1"), any()))
                .thenThrow(new ConflictException("Location name already exists"));

        mvc.perform(put("/api/v1/locations/loc-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"Bangalore\",\"kind\":\"COELAB\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void deleteIs204WithNoBody() throws Exception {
        mvc.perform(delete("/api/v1/locations/loc-1"))
                .andExpect(status().isNoContent());

        verify(service).deleteLocation("loc-1");
    }

    @Test
    void deleteMissingReturns404Problem() throws Exception {
        doThrow(new ResourceNotFoundException("Location", "missing")).when(service).deleteLocation("missing");

        mvc.perform(delete("/api/v1/locations/missing"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteInUseReturns409Problem() throws Exception {
        doThrow(new ConflictException("Cannot delete location: it is in use by users"))
                .when(service).deleteLocation("loc-1");

        mvc.perform(delete("/api/v1/locations/loc-1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Cannot delete location: it is in use by users"));
    }
}
