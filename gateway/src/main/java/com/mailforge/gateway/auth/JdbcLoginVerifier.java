package com.mailforge.gateway.auth;

import at.favre.lib.crypto.bcrypt.BCrypt;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Checks SMTP credentials (username without "@") and mailbox logins (full address).
 * Successful checks are cached briefly because every submission opens a new SASL
 * exchange and bcrypt is deliberately slow. Logins of a module that is not
 * installed on this server are refused even if the tenant has it enabled.
 */
public final class JdbcLoginVerifier implements LoginVerifier {

    private static final Logger log = LoggerFactory.getLogger(JdbcLoginVerifier.class);
    private static final Duration CACHE_TTL = Duration.ofMinutes(5);
    private static final Duration LAST_USED_INTERVAL = Duration.ofMinutes(1);

    private static final String CREDENTIAL_SQL = """
            SELECT c.id, c.username, c.password_hash
            FROM smtp_credential c
            JOIN tenant t ON t.id = c.tenant_id
            WHERE c.username = ? AND c.status = 'ACTIVE' AND t.status = 'ACTIVE' AND t.smtp_enabled
            """;
    private static final String MAILBOX_SQL = """
            SELECT m.id, m.address, m.password_hash
            FROM mailbox m
            JOIN domain d ON d.id = m.domain_id
            JOIN tenant t ON t.id = m.tenant_id
            WHERE m.address = ? AND m.active AND d.active AND d.verified
              AND t.status = 'ACTIVE' AND t.inbox_enabled
            """;

    private final DataSource dataSource;
    private final Clock clock;
    private final boolean credentialsEnabled;
    private final boolean mailboxesEnabled;
    private final Map<String, CachedLogin> cache = new ConcurrentHashMap<>();
    private final Map<Long, Instant> lastUsedWrites = new ConcurrentHashMap<>();

    public JdbcLoginVerifier(DataSource dataSource, Clock clock, boolean credentialsEnabled, boolean mailboxesEnabled) {
        this.dataSource = dataSource;
        this.clock = clock;
        this.credentialsEnabled = credentialsEnabled;
        this.mailboxesEnabled = mailboxesEnabled;
    }

    @Override
    public Optional<String> verify(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            return Optional.empty();
        }
        String normalized = username.trim().toLowerCase(Locale.ROOT);
        boolean mailbox = normalized.contains("@");
        if (mailbox ? !mailboxesEnabled : !credentialsEnabled) {
            return Optional.empty();
        }
        String fingerprint = fingerprint(normalized, password);
        Instant now = clock.instant();
        CachedLogin cached = cache.get(fingerprint);
        if (cached != null && cached.expiresAt().isAfter(now)) {
            return Optional.of(cached.login());
        }
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(mailbox ? MAILBOX_SQL : CREDENTIAL_SQL)) {
            statement.setString(1, normalized);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                long id = rs.getLong(1);
                String login = rs.getString(2);
                String hash = rs.getString(3);
                if (!BCrypt.verifyer().verify(password.toCharArray(), hash).verified) {
                    return Optional.empty();
                }
                cache.put(fingerprint, new CachedLogin(login, now.plus(CACHE_TTL)));
                if (!mailbox) {
                    touchCredential(connection, id, now);
                }
                return Optional.of(login);
            }
        } catch (SQLException e) {
            log.error("login lookup failed for {}", normalized, e);
            return Optional.empty();
        }
    }

    private void touchCredential(Connection connection, long credentialId, Instant now) throws SQLException {
        Instant last = lastUsedWrites.get(credentialId);
        if (last != null && last.plus(LAST_USED_INTERVAL).isAfter(now)) {
            return;
        }
        lastUsedWrites.put(credentialId, now);
        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE smtp_credential SET last_used_at = ? WHERE id = ?")) {
            update.setTimestamp(1, Timestamp.from(now));
            update.setLong(2, credentialId);
            update.executeUpdate();
        }
    }

    private static String fingerprint(String username, String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(username.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(password.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private record CachedLogin(String login, Instant expiresAt) {}
}
