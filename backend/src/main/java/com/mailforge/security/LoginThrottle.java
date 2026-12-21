package com.mailforge.security;

import com.mailforge.common.ApiException;
import com.mailforge.common.ErrorCode;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Blocks a client address or account after repeated failed logins. */
@Component
public class LoginThrottle {

    private static final int MAX_FAILURES = 10;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    private final Map<String, Window> failures = new ConcurrentHashMap<>();

    public void check(String... keys) {
        Instant now = Instant.now();
        for (String key : keys) {
            Window window = failures.get(key);
            if (window != null && window.until().isAfter(now) && window.count() >= MAX_FAILURES) {
                throw new ApiException(ErrorCode.RATE_LIMITED, "Too many failed attempts, try again later");
            }
        }
    }

    public void recordFailure(String... keys) {
        Instant now = Instant.now();
        for (String key : keys) {
            failures.compute(key, (k, w) -> w == null || w.until().isBefore(now)
                    ? new Window(1, now.plus(WINDOW))
                    : new Window(w.count() + 1, w.until()));
        }
        if (failures.size() > 10_000) {
            failures.values().removeIf(w -> w.until().isBefore(now));
        }
    }

    public void reset(String... keys) {
        for (String key : keys) {
            failures.remove(key);
        }
    }

    private record Window(int count, Instant until) {}
}
