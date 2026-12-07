package com.bridgelabz.labone;

import static org.assertj.core.api.Assertions.assertThat;

import com.bridgelabz.labone.repository.CoeLabRepository;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.repository.LocationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The app starts on TiDB: V1 applies, Hibernate's schema check passes, and the reference data reads back. */
class LabOneApplicationTests extends IntegrationTest {

    @Autowired
    DesignationRepository designations;

    @Autowired
    LocationRepository locations;

    @Autowired
    CoeLabRepository coeLabs;

    @Test
    void migrationsApplyAndReferenceDataLoads() {
        assertThat(designations.findById("CEO")).get()
                .satisfies(ceo -> assertThat(ceo.getRank()).isEqualTo((short) 100));
        assertThat(designations.count()).isEqualTo(10);
        assertThat(locations.count()).isEqualTo(5);
        assertThat(coeLabs.findAll()).extracting("code").containsExactlyInAnyOrder("CHT-CoE", "SRM-CoE", "GLA-CoE");
    }
}
