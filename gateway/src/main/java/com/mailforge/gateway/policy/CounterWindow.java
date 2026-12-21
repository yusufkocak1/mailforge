package com.mailforge.gateway.policy;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public enum CounterWindow {
    MINUTE(ChronoUnit.MINUTES),
    HOUR(ChronoUnit.HOURS),
    DAY(ChronoUnit.DAYS);

    private final ChronoUnit unit;

    CounterWindow(ChronoUnit unit) {
        this.unit = unit;
    }

    public Instant start(Instant now) {
        return now.truncatedTo(unit);
    }
}
