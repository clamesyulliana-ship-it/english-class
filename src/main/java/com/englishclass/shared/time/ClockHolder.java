package com.englishclass.shared.time;

import java.time.Clock;
import java.time.Instant;

public final class ClockHolder {

    private static volatile Clock clock = Clock.systemUTC();

    private ClockHolder() {
    }

    public static void use(Clock value) {
        clock = value;
    }

    public static Instant instant() {
        return clock.instant();
    }
}
