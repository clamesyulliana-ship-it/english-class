package com.englishclass.config;

import com.englishclass.shared.time.ClockHolder;
import com.englishclass.shared.time.MutableClock;
import java.time.Clock;
import java.time.Instant;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    @Bean
    Clock clock(AppProperties properties) {
        Clock clock = "mutable".equalsIgnoreCase(properties.getClock().getMode())
                ? new MutableClock(Instant.parse("2026-02-01T12:00:00Z"))
                : Clock.systemUTC();
        ClockHolder.use(clock);
        return clock;
    }
}
