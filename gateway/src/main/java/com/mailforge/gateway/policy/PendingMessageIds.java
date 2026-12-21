package com.mailforge.gateway.policy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Message-IDs read from the mail log before the policy service stored the
 * message row (log reader and SMTP session race each other).
 */
public class PendingMessageIds {

    private static final Duration TTL = Duration.ofMinutes(15);

    private final Clock clock;
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    public PendingMessageIds(Clock clock) {
        this.clock = clock;
    }

    public void put(String queueId, String messageId) {
        Instant now = clock.instant();
        entries.values().removeIf(e -> e.expiresAt().isBefore(now));
        entries.put(queueId, new Entry(messageId, now.plus(TTL)));
    }

    public String take(String queueId) {
        Entry entry = entries.remove(queueId);
        return entry == null || entry.expiresAt().isBefore(clock.instant()) ? null : entry.messageId();
    }

    private record Entry(String messageId, Instant expiresAt) {}
}
