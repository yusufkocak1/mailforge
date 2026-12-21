package com.mailforge.gateway.policy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;

public class SendCounterRepository {

    private static final String SELECT_SQL = """
            SELECT count FROM send_counter
            WHERE subject_type = ? AND subject_id = ? AND window_type = ? AND window_start = ?
            """;
    private static final String UPSERT_SQL = """
            INSERT INTO send_counter (subject_type, subject_id, window_type, window_start, count)
            VALUES (?, ?, ?, ?, 1)
            ON CONFLICT (subject_type, subject_id, window_type, window_start)
            DO UPDATE SET count = send_counter.count + 1
            """;

    private final DataSource dataSource;

    public SendCounterRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** Returns the first check whose limit is already reached, or increments every counter. */
    public Optional<CounterCheck> consume(List<CounterCheck> checks, Instant now) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            try (PreparedStatement select = connection.prepareStatement(SELECT_SQL)) {
                for (CounterCheck check : checks) {
                    if (!check.limited()) {
                        continue;
                    }
                    bind(select, check, now);
                    try (ResultSet rs = select.executeQuery()) {
                        if (rs.next() && rs.getInt(1) >= check.limit()) {
                            return Optional.of(check);
                        }
                    }
                }
            }
            try (PreparedStatement upsert = connection.prepareStatement(UPSERT_SQL)) {
                for (CounterCheck check : checks) {
                    bind(upsert, check, now);
                    upsert.addBatch();
                }
                upsert.executeBatch();
            }
            return Optional.empty();
        }
    }

    private static void bind(PreparedStatement statement, CounterCheck check, Instant now) throws SQLException {
        statement.setString(1, check.subjectType());
        statement.setLong(2, check.subjectId());
        statement.setString(3, check.window().name());
        statement.setTimestamp(4, Timestamp.from(check.window().start(now)));
    }
}
