package com.mailforge.delivery;

import com.mailforge.delivery.DeliveryDtos.DayStats;
import com.mailforge.delivery.DeliveryDtos.DeliveryPage;
import com.mailforge.delivery.DeliveryDtos.DeliveryRow;
import com.mailforge.delivery.DeliveryDtos.Overview;
import com.mailforge.tenant.Tenant;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class DeliveryQueryService {

    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");
    private static final Set<String> STATUSES = Set.of("SENT", "DEFERRED", "BOUNCED", "EXPIRED");
    private static final String SELECT = """
            SELECT e.id, e.message_id, m.queue_id, m.message_id AS header_id, m.login, m.sender, e.recipient,
                   e.status, e.dsn, e.detail, e.relay, e.occurred_at
            FROM mailforge.delivery_event e
            JOIN mailforge.outbound_message m ON m.id = e.message_id
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public DeliveryQueryService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Filter(String status, String query, Instant from, Instant to) {}

    public DeliveryPage search(Long tenantId, Filter filter, int page, int size) {
        MapSqlParameterSource params = new MapSqlParameterSource("tenantId", tenantId);
        String where = where(filter, params);
        long total = jdbc.queryForObject("SELECT count(*) FROM mailforge.delivery_event e "
                + "JOIN mailforge.outbound_message m ON m.id = e.message_id " + where, params, Long.class);
        params.addValue("limit", size).addValue("offset", (long) page * size);
        List<DeliveryRow> rows = jdbc.query(SELECT + where + " ORDER BY e.occurred_at DESC, e.id DESC LIMIT :limit OFFSET :offset",
                params, (rs, i) -> row(rs));
        return new DeliveryPage(rows, page, size, total);
    }

    public void stream(Long tenantId, Filter filter, int max, Consumer<DeliveryRow> consumer) {
        MapSqlParameterSource params = new MapSqlParameterSource("tenantId", tenantId).addValue("limit", max);
        String where = where(filter, params);
        jdbc.query(SELECT + where + " ORDER BY e.occurred_at DESC, e.id DESC LIMIT :limit", params,
                rs -> {
                    consumer.accept(row(rs));
                });
    }

    public Overview overview(Tenant tenant) {
        Long tenantId = tenant.getId();
        MapSqlParameterSource params = new MapSqlParameterSource("tenantId", tenantId)
                .addValue("since", Timestamp.from(LocalDate.now(ZONE).minusDays(6).atStartOfDay(ZONE).toInstant()));
        Map<LocalDate, long[]> byDay = new HashMap<>();
        jdbc.query("""
                SELECT (e.occurred_at AT TIME ZONE 'Europe/Istanbul')::date AS day, e.status, count(*) AS n
                FROM mailforge.delivery_event e
                WHERE e.tenant_id = :tenantId AND e.occurred_at >= :since
                GROUP BY 1, 2
                """, params, rs -> {
            long[] counts = byDay.computeIfAbsent(rs.getDate("day").toLocalDate(), d -> new long[3]);
            switch (rs.getString("status")) {
                case "SENT" -> counts[0] += rs.getLong("n");
                case "BOUNCED", "EXPIRED" -> counts[1] += rs.getLong("n");
                case "DEFERRED" -> counts[2] += rs.getLong("n");
                default -> { }
            }
        });
        List<DayStats> days = new ArrayList<>();
        LocalDate today = LocalDate.now(ZONE);
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            long[] c = byDay.getOrDefault(day, new long[3]);
            days.add(new DayStats(day, c[0], c[1], c[2]));
        }
        DayStats todayStats = days.get(days.size() - 1);

        Long submittedToday = jdbc.queryForObject("""
                SELECT coalesce(sum(count), 0) FROM mailforge.send_counter
                WHERE subject_type = 'TENANT' AND subject_id = :tenantId AND window_type = 'DAY'
                  AND window_start = date_trunc('day', now() AT TIME ZONE 'UTC') AT TIME ZONE 'UTC'
                """, params, Long.class);
        long domains = count("SELECT count(*) FROM mailforge.domain WHERE tenant_id = :tenantId", params);
        long unverified = count("SELECT count(*) FROM mailforge.domain WHERE tenant_id = :tenantId AND NOT verified", params);
        long mailboxes = count("SELECT count(*) FROM mailforge.mailbox WHERE tenant_id = :tenantId", params);
        long activeCredentials = count("SELECT count(*) FROM mailforge.smtp_credential WHERE tenant_id = :tenantId AND status = 'ACTIVE'", params);
        long suspended = count("SELECT count(*) FROM mailforge.smtp_credential WHERE tenant_id = :tenantId AND status = 'SUSPENDED'", params);

        List<String> warnings = new ArrayList<>();
        if (unverified > 0) {
            warnings.add("UNVERIFIED_DOMAINS");
        }
        if (suspended > 0) {
            warnings.add("SUSPENDED_CREDENTIALS");
        }
        if (tenant.getDailySendLimit() > 0 && submittedToday != null && submittedToday >= tenant.getDailySendLimit() * 0.9) {
            warnings.add("DAILY_LIMIT_NEAR");
        }
        long sentAndBounced = todayStats.sent() + todayStats.bounced();
        if (sentAndBounced >= 20 && todayStats.bounced() * 100 / sentAndBounced >= 10) {
            warnings.add("HIGH_BOUNCE_RATE");
        }
        return new Overview(todayStats.sent(), todayStats.bounced(), todayStats.deferred(),
                submittedToday == null ? 0 : submittedToday, tenant.getDailySendLimit(), domains, unverified,
                mailboxes, activeCredentials, suspended, tenant.isSmtpEnabled(), tenant.isInboxEnabled(), days, warnings);
    }

    private long count(String sql, MapSqlParameterSource params) {
        Long value = jdbc.queryForObject(sql, params, Long.class);
        return value == null ? 0 : value;
    }

    private static String where(Filter filter, MapSqlParameterSource params) {
        StringBuilder sb = new StringBuilder(" WHERE e.tenant_id = :tenantId");
        if (filter.status() != null && STATUSES.contains(filter.status().toUpperCase(Locale.ROOT))) {
            sb.append(" AND e.status = :status");
            params.addValue("status", filter.status().toUpperCase(Locale.ROOT));
        }
        if (filter.query() != null && !filter.query().isBlank()) {
            sb.append(" AND (e.recipient ILIKE :q OR m.sender ILIKE :q OR m.queue_id = :exact OR m.message_id ILIKE :q)");
            String q = filter.query().trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            params.addValue("q", "%" + q + "%").addValue("exact", filter.query().trim());
        }
        if (filter.from() != null) {
            sb.append(" AND e.occurred_at >= :from");
            params.addValue("from", Timestamp.from(filter.from()));
        }
        if (filter.to() != null) {
            sb.append(" AND e.occurred_at < :to");
            params.addValue("to", Timestamp.from(filter.to()));
        }
        return sb.toString();
    }

    private static DeliveryRow row(ResultSet rs) throws SQLException {
        return new DeliveryRow(rs.getLong("id"), rs.getLong("message_id"), rs.getString("queue_id"),
                rs.getString("header_id"), rs.getString("login"), rs.getString("sender"), rs.getString("recipient"),
                rs.getString("status"), rs.getString("dsn"), rs.getString("detail"), rs.getString("relay"),
                rs.getTimestamp("occurred_at").toInstant());
    }
}
