package com.bridgelabz.labone.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.bridgelabz.labone.IntegrationTest;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.dto.response.LocationResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Paged, searchable lists (D-39) on real TiDB, against the reference data V1 seeds. */
class OrgListingIntegrationTest extends IntegrationTest {

    @Autowired
    LocationService locations;

    @Autowired
    DesignationService designations;

    @Test
    void searchIsCaseInsensitiveOnCodeOrName() {
        assertThat(locations.getAllLocations("CHEN", PageRequest.of(0, 25)).getContent())
                .extracting(LocationResponse::getName).containsExactly("Chennai");
        assertThat(locations.getAllLocations("coe", PageRequest.of(0, 25)).getTotalElements()).isEqualTo(3);
    }

    @Test
    void pagesAndSortsByEntityField() {
        var page = designations.getAllDesignations(null, PageRequest.of(0, 3, Sort.by("rank").descending()));

        assertThat(page.getContent()).extracting(DesignationResponse::getCode).containsExactly("CEO", "CTO", "COO");
        assertThat(page.getTotalElements()).isEqualTo(10);
        assertThat(page.getTotalPages()).isEqualTo(4);
    }

}

