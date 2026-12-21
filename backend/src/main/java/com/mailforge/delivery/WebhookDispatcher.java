package com.mailforge.delivery;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mailforge.common.CryptoService;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Pushes delivery events to tenant webhooks; retries with backoff, then gives up. */
@Slf4j
@Component
public class WebhookDispatcher {

    static final int MAX_ATTEMPTS = 8;
    private static final int BATCH = 100;

    private final JdbcTemplate jdbc;
    private final WebhookSender sender;
    private final WebhookUrlGuard urlGuard;
    private final CryptoService crypto;
    private final ObjectMapper mapper;

    public WebhookDispatcher(JdbcTemplate jdbc, WebhookSender sender, WebhookUrlGuard urlGuard, CryptoService crypto,
                             ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.sender = sender;
        this.urlGuard = urlGuard;
        this.crypto = crypto;
        this.mapper = mapper;
    }

    private record PendingEvent(long id, int attempts, String url, String secretEnc, Map<String, Object> payload) {}

    @Scheduled(fixedDelayString = "${mailforge.webhook-interval-ms:10000}", initialDelay = 15000)
    public void dispatch() {
        List<PendingEvent> events = jdbc.query("""
                SELECT e.id, e.webhook_attempts, t.webhook_url, t.webhook_secret_enc, e.recipient, e.status, e.dsn,
                       e.detail, e.occurred_at, m.queue_id, m.message_id, m.sender, m.login, e.message_id AS mid
                FROM mailforge.delivery_event e
                JOIN mailforge.outbound_message m ON m.id = e.message_id
                JOIN mailforge.tenant t ON t.id = e.tenant_id
                WHERE e.webhook_state = 'PENDING' AND e.webhook_next_at <= now()
                ORDER BY e.id
                LIMIT ?
                """, (rs, i) -> {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("id", "evt_" + rs.getLong("id"));
            payload.put("type", "delivery." + rs.getString("status").toLowerCase());
            payload.put("occurredAt", rs.getTimestamp("occurred_at").toInstant().toString());
            payload.put("messageId", rs.getString("message_id"));
            payload.put("queueId", rs.getString("queue_id"));
            payload.put("sender", rs.getString("sender"));
            payload.put("smtpUsername", rs.getString("login"));
            payload.put("recipient", rs.getString("recipient"));
            payload.put("status", rs.getString("status"));
            payload.put("dsn", rs.getString("dsn"));
            payload.put("detail", rs.getString("detail"));
            return new PendingEvent(rs.getLong("id"), rs.getInt("webhook_attempts"), rs.getString("webhook_url"),
                    rs.getString("webhook_secret_enc"), payload);
        }, BATCH);

        for (PendingEvent event : events) {
            deliver(event);
        }
    }

    private void deliver(PendingEvent event) {
        if (event.url() == null || event.url().isBlank() || event.secretEnc() == null) {
            jdbc.update("UPDATE mailforge.delivery_event SET webhook_state = 'SKIPPED' WHERE id = ?", event.id());
            return;
        }
        int status;
        try {
            String body = mapper.writeValueAsString(event.payload());
            status = sender.send(urlGuard.validate(event.url()), crypto.decrypt(event.secretEnc()),
                    String.valueOf(event.payload().get("id")), body);
        } catch (JsonProcessingException | RuntimeException e) {
            log.warn("webhook for event {} not sent: {}", event.id(), e.getMessage());
            status = -1;
        }
        int attempts = event.attempts() + 1;
        if (status >= 200 && status < 300) {
            jdbc.update("UPDATE mailforge.delivery_event SET webhook_state = 'DELIVERED', webhook_attempts = ? WHERE id = ?",
                    attempts, event.id());
        } else if (attempts >= MAX_ATTEMPTS) {
            jdbc.update("UPDATE mailforge.delivery_event SET webhook_state = 'FAILED', webhook_attempts = ? WHERE id = ?",
                    attempts, event.id());
        } else {
            jdbc.update("UPDATE mailforge.delivery_event SET webhook_attempts = ?, webhook_next_at = ? WHERE id = ?",
                    attempts, Timestamp.from(Instant.now().plus(backoff(attempts))), event.id());
        }
    }

    static Duration backoff(int attempts) {
        return Duration.ofSeconds(Math.min(30L << (attempts - 1), 6 * 3600));
    }
}
