package com.bridgelabz.labone.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class ClockConfig {

    /**
     * Provides the system UTC clock for deterministic time-based auth checks and tests.
     */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
