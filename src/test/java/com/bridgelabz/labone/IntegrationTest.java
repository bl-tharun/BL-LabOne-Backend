package com.bridgelabz.labone;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.tidb.TiDBContainer;

/**
 * Base for integration tests (BLO-06): the full app on a real TiDB with the Flyway migrations applied.
 * Extend it and autowire what you test. One container serves every test class, because Spring caches the context
 * and the container is a bean of it. Without Docker these tests are skipped; CI runs them.
 * Tests share the database: insert your own rows (no real people, NFR-07) and don't rely on a table being empty
 * apart from the reference data.
 */
@SpringBootTest
@Import(IntegrationTest.Containers.class)
@Testcontainers(disabledWithoutDocker = true)
public abstract class IntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class Containers {

        @Bean
        @ServiceConnection
        TiDBContainer tidb() {
            return new TiDBContainer("pingcap/tidb:v8.5.7");
        }
    }
}
