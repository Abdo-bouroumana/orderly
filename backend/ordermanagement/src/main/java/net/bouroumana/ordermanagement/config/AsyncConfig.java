package net.bouroumana.ordermanagement.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Turns on @Async: such a method runs in a background thread (used to send emails).
 * Without this, @Async is silently ignored and the caller waits.
 * The threads are configured by spring.task.execution.* in application.properties.
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}
