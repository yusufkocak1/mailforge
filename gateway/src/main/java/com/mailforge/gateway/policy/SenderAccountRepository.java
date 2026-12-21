package com.mailforge.gateway.policy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;

public class SenderAccountRepository {

    private static final Duration CACHE_TTL = Duration.ofSeconds(30);

    private static final String CREDENTIAL_SQL = """
            SELECT c.id, c.tenant_id, c.username, c.status = 'ACTIVE', t.status = 'ACTIVE' AND t.smtp_enabled,
                   c.per_minute_limit, c.per_hour_limit, c.per_day_limit, t.daily_send_limit, c.allowed_ips
            FROM smtp_credential c
            JOIN tenant t ON t.id = c.tenant_id
            WHERE c.username = ?
            """;
    private static final String MAILBOX_SQL = """
            SELECT m.id, m.tenant_id, m.address, m.active, t.status = 'ACTIVE' AND t.inbox_enabled,
                   0, 0, 0, t.daily_send_limit, NULL
            FROM mailbox m
            JOIN tenant t ON t.id = m.tenant_id
            WHERE m.address = ?
            """;

    private final DataSource dataSource;
    private final Clock clock;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    public SenderAccountRepository(DataSource dataSource, Clock clock) {
        this.dataSource = dataSource;
        this.clock = clock;
    }

    public Optional<SenderAccount> findByLogin(String login) throws SQLException {
        String key = login.toLowerCase(Locale.ROOT);
        Instant now = clock.instant();
        Cached cached = cache.get(key);
        if (cached != null && cached.expiresAt().isAfter(now)) {
            return cached.account();
        }
        Optional<SenderAccount> account = load(key);
        cache.put(key, new Cached(account, now.plus(CACHE_TTL)));
        return account;
    }

    private Optional<SenderAccount> load(String login) throws SQLException {
        boolean mailbox = login.contains("@");
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(mailbox ? MAILBOX_SQL : CREDENTIAL_SQL)) {
            statement.setString(1, login);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new SenderAccount(
                        mailbox ? SenderAccount.Kind.MAILBOX : SenderAccount.Kind.CREDENTIAL,
                        rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getBoolean(4), rs.getBoolean(5),
                        rs.getInt(6), rs.getInt(7), rs.getInt(8), rs.getInt(9), splitIps(rs.getString(10))));
            }
        }
    }

    private static List<String> splitIps(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split("[,\\s]+")).filter(s -> !s.isBlank()).toList();
    }

    private record Cached(Optional<SenderAccount> account, Instant expiresAt) {}
}
