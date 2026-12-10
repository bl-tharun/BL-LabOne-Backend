package com.bridgelabz.labone.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.response.CoeLabResponse;
import com.bridgelabz.labone.dto.response.LocationResponse;
import com.bridgelabz.labone.exception.GlobalExceptionHandler;
import com.bridgelabz.labone.security.SecurityConfig;
import com.bridgelabz.labone.service.AppUserService;
import com.bridgelabz.labone.service.CoeLabService;
import com.bridgelabz.labone.service.LocationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringJUnitWebConfig(
        classes = {
                LocationController.class,
                CoeLabController.class,
                GlobalExceptionHandler.class,
                SecurityConfig.class,
                OrgControllerSecurityTest.TestBeans.class
        },
        initializers = ConfigDataApplicationContextInitializer.class
)
@ImportAutoConfiguration({
        DispatcherServletAutoConfiguration.class,
        WebMvcAutoConfiguration.class,
        HttpMessageConvertersAutoConfiguration.class,
        JacksonAutoConfiguration.class,
        SecurityAutoConfiguration.class,
        ServletWebSecurityAutoConfiguration.class
})
class OrgControllerSecurityTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private LocationService locationService;

    @Autowired
    private CoeLabService coeLabService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        reset(locationService, coeLabService);
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();

        LocationResponse loc = new LocationResponse("loc-1", "BLR-LAB", "Bangalore", "HeadOffice", null, null);
        when(locationService.createLocation(any())).thenReturn(loc);
        when(locationService.updateLocation(eq("loc-1"), any())).thenReturn(loc);

        CoeLabResponse coe = new CoeLabResponse(
                "coe-1", "SRM-COE", "SRM CoE", "SRMIST", "loc-1", "f8f099df1cb2e8ca22b5d2510d218eed", null, null);
        when(coeLabService.createCoeLab(any())).thenReturn(coe);
        when(coeLabService.updateCoeLab(eq("coe-1"), any())).thenReturn(coe);
    }

    @Test
    @WithMockUser(roles = "SE")
    void createLocation_asEngineer_returns403() throws Exception {
        mockMvc.perform(post(AppConstants.LOCATION_API)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"BLR-LAB\",\"name\":\"Bangalore\",\"kind\":\"HeadOffice\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CEO")
    void createLocation_asCeo_returns201() throws Exception {
        mockMvc.perform(post(AppConstants.LOCATION_API)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"BLR-LAB\",\"name\":\"Bangalore\",\"kind\":\"HeadOffice\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("loc-1"));
    }

    @Test
    @WithMockUser(roles = "SE")
    void updateLocation_asEngineer_returns403() throws Exception {
        mockMvc.perform(put(AppConstants.LOCATION_API + "/loc-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"BLR-LAB\",\"name\":\"Bangalore\",\"kind\":\"HeadOffice\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "COO")
    void updateLocation_asCoo_returns200() throws Exception {
        mockMvc.perform(put(AppConstants.LOCATION_API + "/loc-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"BLR-LAB\",\"name\":\"Bangalore\",\"kind\":\"HeadOffice\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "CTO")
    void deleteLocation_asCto_returns403() throws Exception {
        mockMvc.perform(delete(AppConstants.LOCATION_API + "/loc-1"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CEO")
    void deleteLocation_asCeo_returns204() throws Exception {
        mockMvc.perform(delete(AppConstants.LOCATION_API + "/loc-1"))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(roles = "COO")
    void createCoeLab_asCoo_returns403() throws Exception {
        mockMvc.perform(post(AppConstants.COE_LAB_API)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"SRM CoE\",\"university\":\"SRMIST\",\"locationId\":\"loc-1\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CTO")
    void createCoeLab_asCto_returns201() throws Exception {
        mockMvc.perform(post(AppConstants.COE_LAB_API)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"SRM CoE\",\"university\":\"SRMIST\",\"locationId\":\"loc-1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("coe-1"));
    }

    @Test
    @WithMockUser(roles = "SE")
    void updateCoeLab_asEngineer_returns403() throws Exception {
        mockMvc.perform(put(AppConstants.COE_LAB_API + "/coe-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"SRM CoE\",\"university\":\"SRMIST\",\"locationId\":\"loc-1\",\"headUserId\":\"f8f099df1cb2e8ca22b5d2510d218eed\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CEO")
    void updateCoeLab_with32CharHexHeadUserId_asCeo_returns200() throws Exception {
        mockMvc.perform(put(AppConstants.COE_LAB_API + "/coe-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SRM-COE\",\"name\":\"SRM CoE\",\"university\":\"SRMIST\",\"locationId\":\"loc-1\",\"headUserId\":\"f8f099df1cb2e8ca22b5d2510d218eed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headUserId").value("f8f099df1cb2e8ca22b5d2510d218eed"));
    }

    @Test
    @WithMockUser(roles = "SE")
    void deleteCoeLab_asEngineer_returns403() throws Exception {
        mockMvc.perform(delete(AppConstants.COE_LAB_API + "/coe-1"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CEO")
    void deleteCoeLab_asCeo_returns204() throws Exception {
        mockMvc.perform(delete(AppConstants.COE_LAB_API + "/coe-1"))
                .andExpect(status().isNoContent());
    }

    @TestConfiguration
    static class TestBeans {

        @Bean
        LocationService locationService() {
            return mock(LocationService.class);
        }

        @Bean
        CoeLabService coeLabService() {
            return mock(CoeLabService.class);
        }

        @Bean
        AppUserService appUserService() {
            return mock(AppUserService.class);
        }
    }
}
