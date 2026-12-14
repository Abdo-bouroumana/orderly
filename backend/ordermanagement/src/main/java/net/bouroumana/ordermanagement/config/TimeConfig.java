package net.bouroumana.ordermanagement.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * The application's clock. Business code asks it for the time (Instant.now(clock))
 * instead of calling Instant.now(), so tests can replace it with a fixed clock and check
 * time-based rules (such as the 7-day return window) without waiting.
 */
@Configuration
public class TimeConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
