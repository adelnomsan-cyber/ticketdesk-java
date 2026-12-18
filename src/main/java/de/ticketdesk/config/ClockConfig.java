package de.ticketdesk.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The application never calls {@code Instant.now()} directly: every timestamp is taken from the
 * injected {@link Clock} so SLA behaviour can be tested with a fixed or moving clock.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
