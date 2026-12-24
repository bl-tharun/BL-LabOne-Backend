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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.labone.dto.response.CoeLabResponse;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.GlobalExceptionHandler;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.service.CoeLabService;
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

class CoeLabControllerTest {

    private final CoeLabService service = mock(CoeLabService.class);

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new CoeLabController(service))
            .setControllerAdvice(new GlobalExceptionHandler())
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .build();

    private final CoeLabResponse srm = new CoeLabResponse(
            "coe-1", "SRM-COE", "SRM CoE", "SRMIST", "loc-1", "head-1", null, null);

    @Test
    void listIsAPageWithSearchAndSortPassedToService() throws Exception {
        when(service.getAllCoeLabs(eq("srm"), any()))
                .thenReturn(new PageImpl<>(List.of(srm), PageRequest.of(0, 2), 1));

        mvc.perform(get("/api/v1/coe-labs").param("q", "srm").param("page", "0").param("size", "2")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("SRM CoE"))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.page.size").value(2));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(service).getAllCoeLabs(eq("srm"), pageable.capture());
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by("name").ascending());
    }

    @Test
    void getById_found_returns200() throws Exception {
        when(service.getCoeLabById("coe-1")).thenReturn(srm);

        mvc.perform(get("/api/v1/coe-labs/coe-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SRM-COE"));
    }

    @Test
    void getById_missing_returns404() throws Exception {
        when(service.getCoeLabById("missing")).thenThrow(new ResourceNotFoundException("CoeLab", "missing"));

        mvc.perform(get("/api/v1/coe-labs/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void create_valid_returns201() throws Exception {
        when(service.createCoeLab(any())).thenReturn(srm);

        mvc.perform(post("/api/v1/coe-labs").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"SRM CoE\",\"university\":\"SRMIST\",\"locationId\":\"loc-1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("coe-1"));
    }

    @Test
    void create_missingRequiredFields_returns400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/v1/coe-labs").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"\",\"name\":\"\",\"university\":\"\",\"locationId\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                .andExpect(jsonPath("$.errors.length()").value(4));
    }

    @Test
    void create_duplicateCode_returns409() throws Exception {
        when(service.createCoeLab(any())).thenThrow(new ConflictException("CoeLab code already exists"));

        mvc.perform(post("/api/v1/coe-labs").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"SRM CoE\",\"university\":\"SRMIST\",\"locationId\":\"loc-1\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void create_invalidHeadRule_returns422() throws Exception {
        when(service.createCoeLab(any())).thenThrow(new BusinessRuleException("Head user must be ACTIVE"));

        mvc.perform(post("/api/v1/coe-labs").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"SRM CoE\",\"university\":\"SRMIST\",\"locationId\":\"loc-1\",\"headUserId\":\"head-1\"}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void update_valid_returns200() throws Exception {
        when(service.updateCoeLab(eq("coe-1"), any())).thenReturn(srm);

        mvc.perform(put("/api/v1/coe-labs/coe-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"SRM CoE\",\"university\":\"SRMIST\",\"locationId\":\"loc-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("coe-1"));
    }

    @Test
    void update_blankUniversity_returns400() throws Exception {
        mvc.perform(put("/api/v1/coe-labs/coe-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"SRM CoE\",\"university\":\"\",\"locationId\":\"loc-1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("university"));
    }

    @Test
    void update_missing_returns404() throws Exception {
        when(service.updateCoeLab(eq("missing"), any()))
                .thenThrow(new ResourceNotFoundException("CoeLab", "missing"));

        mvc.perform(put("/api/v1/coe-labs/missing").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"SRM CoE\",\"university\":\"SRMIST\",\"locationId\":\"loc-1\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void update_duplicateName_returns409() throws Exception {
        when(service.updateCoeLab(eq("coe-1"), any()))
                .thenThrow(new ConflictException("CoeLab name already exists"));

        mvc.perform(put("/api/v1/coe-labs/coe-1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"GLA CoE\",\"university\":\"SRMIST\",\"locationId\":\"loc-1\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void delete_valid_returns204() throws Exception {
        mvc.perform(delete("/api/v1/coe-labs/coe-1"))
                .andExpect(status().isNoContent());

        verify(service).deleteCoeLab("coe-1");
    }

    @Test
    void delete_missing_returns404() throws Exception {
        doThrow(new ResourceNotFoundException("CoeLab", "missing")).when(service).deleteCoeLab("missing");

        mvc.perform(delete("/api/v1/coe-labs/missing"))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_inUse_returns409() throws Exception {
        doThrow(new ConflictException("Cannot delete CoE lab: it is in use by projects"))
                .when(service).deleteCoeLab("coe-1");

        mvc.perform(delete("/api/v1/coe-labs/coe-1"))
                .andExpect(status().isConflict());
    }
}
