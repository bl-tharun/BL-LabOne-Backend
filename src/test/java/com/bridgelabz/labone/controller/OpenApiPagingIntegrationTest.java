package com.bridgelabz.labone.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.constant.AppConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

class OpenApiPagingIntegrationTest extends IntegrationTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // A bare Pageable is documented as one "pageable" object whose example sends sort=["string"], which the API rejects.
    @ParameterizedTest
    @ValueSource(strings = {
            AppConstants.APP_USER_API,
            AppConstants.LOCATION_API,
            AppConstants.COE_LAB_API,
            AppConstants.PROJECT_API,
            AppConstants.DESIGNATION_API})
    void listEndpointDocumentsPageSizeAndSortAsSeparateQueryParams(String path) throws Exception {
        String parameterNames = "$.paths['" + path + "'].get.parameters[*].name";

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(parameterNames, hasItems("page", "size", "sort")))
                .andExpect(jsonPath(parameterNames, not(hasItem("pageable"))));
    }
}
