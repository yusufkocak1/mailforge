package com.mailforge.gateway.maillog;

import com.mailforge.gateway.policy.PendingMessageIds;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import javax.sql.DataSource;

public class DeliveryRecorder {

    private static final String FIND_MESSAGE_SQL = """
            SELECT m.id, m.tenant_id, t.webhook_url IS NOT NULL AND t.webhook_url <> ''
            FROM outbound_message m
            JOIN tenant t ON t.id = m.tenant_id
            WHERE m.queue_id = ? AND m.created_at > now() - interval '7 days'
            ORDER BY m.created_at DESC
            LIMIT 1
            """;
    private static final String INSERT_EVENT_SQL = """
            INSERT INTO delivery_event (message_id, tenant_id, recipient, status, dsn, detail, relay, webhook_state)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String UPDATE_MESSAGE_ID_SQL = """
            UPDATE outbound_message SET message_id = ?
            WHERE id = (SELECT id FROM outbound_message
                        WHERE queue_id = ? AND created_at > now() - interval '1 day'
                        ORDER BY created_at DESC LIMIT 1)
            """;

    private final DataSource dataSource;
    private final PendingMessageIds pendingMessageIds;

    public DeliveryRecorder(DataSource dataSource, PendingMessageIds pendingMessageIds) {
        this.dataSource = dataSource;
        this.pendingMessageIds = pendingMessageIds;
    }

    public void record(MaillogEvent event) throws SQLException {
        switch (event) {
            case MaillogEvent.MessageIdAssigned assigned -> recordMessageId(assigned);
            case MaillogEvent.Delivery delivery -> recordDelivery(delivery);
        }
    }

    private void recordMessageId(MaillogEvent.MessageIdAssigned event) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement update = connection.prepareStatement(UPDATE_MESSAGE_ID_SQL)) {
            update.setString(1, truncate(event.messageId(), 500));
            update.setString(2, event.queueId());
            if (update.executeUpdate() == 0) {
                pendingMessageIds.put(event.queueId(), truncate(event.messageId(), 500));
            }
        }
    }

    private void recordDelivery(MaillogEvent.Delivery event) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement find = connection.prepareStatement(FIND_MESSAGE_SQL)) {
            find.setString(1, event.queueId());
            try (ResultSet rs = find.executeQuery()) {
                if (!rs.next()) {
                    return;
                }
                try (PreparedStatement insert = connection.prepareStatement(INSERT_EVENT_SQL)) {
                    insert.setLong(1, rs.getLong(1));
                    insert.setLong(2, rs.getLong(2));
                    insert.setString(3, truncate(event.recipient(), 320));
                    insert.setString(4, event.status());
                    insert.setString(5, event.dsn());
                    insert.setString(6, truncate(event.detail(), 2000));
                    insert.setString(7, truncate(event.relay(), 255));
                    insert.setString(8, rs.getBoolean(3) ? "PENDING" : "SKIPPED");
                    insert.executeUpdate();
                }
            }
        }
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
