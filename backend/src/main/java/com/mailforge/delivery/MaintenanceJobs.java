package com.mailforge.delivery;

import com.mailforge.audit.AuditService;
import com.mailforge.credential.CredentialService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
public class MaintenanceJobs {

    static final int MIN_EVENTS = 20;
    static final int MAX_BOUNCE_PERCENT = 30;
    static final int SPIKE_FACTOR = 10;
    static final int SPIKE_MIN_MESSAGES = 200;

    private final JdbcTemplate jdbc;
    private final AuditService audit;

    public MaintenanceJobs(JdbcTemplate jdbc, AuditService audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    /**
     * Suspends credentials that bounce a lot or suddenly send far more than usual,
     * before they burn the server's IP reputation for every tenant.
     */
    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    @Transactional
    public void suspendAbusiveCredentials() {
        jdbc.query("""
                SELECT m.credential_id, m.tenant_id,
                       count(*) FILTER (WHERE e.status IN ('BOUNCED', 'EXPIRED')) AS bounced,
                       count(*) FILTER (WHERE e.status IN ('SENT', 'BOUNCED', 'EXPIRED')) AS finished
                FROM mailforge.delivery_event e
                JOIN mailforge.outbound_message m ON m.id = e.message_id
                JOIN mailforge.smtp_credential c ON c.id = m.credential_id AND c.status = 'ACTIVE'
                WHERE e.occurred_at > now() - interval '1 hour'
                GROUP BY m.credential_id, m.tenant_id
                """, rs -> {
            long finished = rs.getLong("finished");
            long bounced = rs.getLong("bounced");
            if (finished >= MIN_EVENTS && bounced * 100 / finished >= MAX_BOUNCE_PERCENT) {
                suspend(rs.getLong("credential_id"), rs.getLong("tenant_id"),
                        "bounce rate " + (bounced * 100 / finished) + "% in the last hour");
            }
        });
        jdbc.query("""
                SELECT c.id, c.tenant_id,
                       coalesce((SELECT count FROM mailforge.send_counter s
                                 WHERE s.subject_type = 'CREDENTIAL' AND s.subject_id = c.id AND s.window_type = 'HOUR'
                                   AND s.window_start = date_trunc('hour', now())), 0) AS current_hour,
                       coalesce((SELECT avg(count) FROM mailforge.send_counter s
                                 WHERE s.subject_type = 'CREDENTIAL' AND s.subject_id = c.id AND s.window_type = 'HOUR'
                                   AND s.window_start >= now() - interval '7 days'
                                   AND s.window_start < date_trunc('hour', now())), 0) AS usual_hour
                FROM mailforge.smtp_credential c
                WHERE c.status = 'ACTIVE' AND c.last_used_at > now() - interval '1 hour'
                """, rs -> {
            long current = rs.getLong("current_hour");
            double usual = rs.getDouble("usual_hour");
            if (current >= SPIKE_MIN_MESSAGES && usual > 0 && current > usual * SPIKE_FACTOR) {
                suspend(rs.getLong("id"), rs.getLong("tenant_id"),
                        "sudden spike: " + current + " messages this hour, usually about " + Math.round(usual));
            }
        });
    }

    private void suspend(long credentialId, long tenantId, String reason) {
        int updated = jdbc.update("""
                UPDATE mailforge.smtp_credential SET status = 'SUSPENDED', suspended_reason = ?
                WHERE id = ? AND status = 'ACTIVE'
                """, CredentialService.AUTO_SUSPEND_PREFIX + reason, credentialId);
        if (updated > 0) {
            log.warn("credential {} of tenant {} suspended: {}", credentialId, tenantId, reason);
            audit.record(tenantId, "credential.auto_suspended", "credential", credentialId, reason);
        }
    }

    @Scheduled(cron = "0 17 3 * * *", zone = "Europe/Istanbul")
    @Transactional
    public void purgeOldData() {
        int counters = jdbc.update("""
                DELETE FROM mailforge.send_counter
                WHERE (window_type = 'MINUTE' AND window_start < now() - interval '2 days')
                   OR (window_type = 'HOUR' AND window_start < now() - interval '35 days')
                   OR (window_type = 'DAY' AND window_start < now() - interval '400 days')
                """);
        int messages = jdbc.update("DELETE FROM mailforge.outbound_message WHERE created_at < now() - interval '90 days'");
        log.info("retention: removed {} counters and {} messages", counters, messages);
    }
}
