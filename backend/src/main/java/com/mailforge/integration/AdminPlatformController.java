package com.mailforge.integration;

import com.mailforge.config.MailForgeProperties;
import com.mailforge.domain.DomainDtos.DomainResponse;
import com.mailforge.domain.DomainService;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** Platform screens of the super admin: health, suspended credentials, manual domain verification. */
@RestController
public class AdminPlatformController {

    public record SuspendedCredential(Long id, Long tenantId, String tenantName, String name, String username,
                                      String reason, Instant lastUsedAt) {}

    public record PlatformHealth(List<String> modules, String mailHostname, boolean database, boolean redis,
                                 Instant maillogUpdatedAt, long submittedLastHour, long deferredLastHour,
                                 long bouncedLastHour, long pendingWebhooks, long tenants, long activeTenants) {}

    private final JdbcTemplate jdbc;
    private final StringRedisTemplate redis;
    private final DomainService domainService;
    private final MailForgeProperties properties;

    public AdminPlatformController(JdbcTemplate jdbc, StringRedisTemplate redis, DomainService domainService,
                                   MailForgeProperties properties) {
        this.jdbc = jdbc;
        this.redis = redis;
        this.domainService = domainService;
        this.properties = properties;
    }

    @GetMapping("/api/admin/health")
    public PlatformHealth health() {
        boolean redisUp;
        try {
            redisUp = "PONG".equalsIgnoreCase(redis.getConnectionFactory().getConnection().ping());
        } catch (RuntimeException e) {
            redisUp = false;
        }
        Map<String, Object> stats = jdbc.queryForMap("""
                SELECT
                  (SELECT count(*) FROM mailforge.outbound_message WHERE created_at > now() - interval '1 hour') AS submitted,
                  (SELECT count(*) FROM mailforge.delivery_event WHERE status = 'DEFERRED' AND occurred_at > now() - interval '1 hour') AS deferred,
                  (SELECT count(*) FROM mailforge.delivery_event WHERE status IN ('BOUNCED','EXPIRED') AND occurred_at > now() - interval '1 hour') AS bounced,
                  (SELECT count(*) FROM mailforge.delivery_event WHERE webhook_state = 'PENDING') AS webhooks,
                  (SELECT count(*) FROM mailforge.tenant) AS tenants,
                  (SELECT count(*) FROM mailforge.tenant WHERE status = 'ACTIVE') AS active_tenants,
                  (SELECT updated_at FROM mailforge.maillog_cursor WHERE id = 1) AS maillog
                """);
        Object maillog = stats.get("maillog");
        return new PlatformHealth(properties.installedModules().stream().sorted().toList(), properties.mailHostname(),
                true, redisUp, maillog instanceof java.sql.Timestamp ts ? ts.toInstant() : null,
                number(stats.get("submitted")), number(stats.get("deferred")), number(stats.get("bounced")),
                number(stats.get("webhooks")), number(stats.get("tenants")), number(stats.get("active_tenants")));
    }

    @GetMapping("/api/admin/suspended-credentials")
    public List<SuspendedCredential> suspendedCredentials() {
        return jdbc.query("""
                SELECT c.id, c.tenant_id, t.name AS tenant_name, c.name, c.username, c.suspended_reason, c.last_used_at
                FROM mailforge.smtp_credential c JOIN mailforge.tenant t ON t.id = c.tenant_id
                WHERE c.status = 'SUSPENDED' ORDER BY c.id DESC
                """, (rs, i) -> new SuspendedCredential(rs.getLong("id"), rs.getLong("tenant_id"),
                rs.getString("tenant_name"), rs.getString("name"), rs.getString("username"),
                rs.getString("suspended_reason"),
                rs.getTimestamp("last_used_at") == null ? null : rs.getTimestamp("last_used_at").toInstant()));
    }

    @PostMapping("/api/admin/domains/{id}/force-verify")
    public DomainResponse forceVerify(@PathVariable Long id) {
        return domainService.toResponse(domainService.forceVerify(id));
    }

    private static long number(Object value) {
        return value instanceof Number n ? n.longValue() : 0;
    }
}
