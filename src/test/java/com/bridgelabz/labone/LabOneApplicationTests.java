package com.bridgelabz.labone;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.tidb.TiDBContainer;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class LabOneApplicationTests {

    @Container
    static final TiDBContainer TIDB = new TiDBContainer("pingcap/tidb:v8.5.7");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TIDB::getJdbcUrl);
        registry.add("spring.datasource.username", TIDB::getUsername);
        registry.add("spring.datasource.password", TIDB::getPassword);
    }

    @Test
    void contextLoads() {
    }
}
