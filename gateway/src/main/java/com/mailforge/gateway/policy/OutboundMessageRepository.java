package com.mailforge.gateway.policy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import javax.sql.DataSource;

public class OutboundMessageRepository {

    private static final String INSERT_SQL = """
            INSERT INTO outbound_message
                (queue_id, tenant_id, credential_id, mailbox_id, login, sender, message_id,
                 recipient_count, size_bytes, client_address)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private final DataSource dataSource;
    private final PendingMessageIds pendingMessageIds;

    public OutboundMessageRepository(DataSource dataSource, PendingMessageIds pendingMessageIds) {
        this.dataSource = dataSource;
        this.pendingMessageIds = pendingMessageIds;
    }

    public void save(OutboundMessage message) throws SQLException {
        SenderAccount account = message.account();
        boolean credential = account.kind() == SenderAccount.Kind.CREDENTIAL;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement insert = connection.prepareStatement(INSERT_SQL)) {
            insert.setString(1, message.queueId());
            insert.setLong(2, account.tenantId());
            setNullableLong(insert, 3, credential ? account.id() : null);
            setNullableLong(insert, 4, credential ? null : account.id());
            insert.setString(5, account.login());
            insert.setString(6, message.sender());
            insert.setString(7, pendingMessageIds.take(message.queueId()));
            insert.setInt(8, message.recipientCount());
            insert.setLong(9, message.sizeBytes());
            insert.setString(10, message.clientAddress());
            insert.executeUpdate();
        }
    }

    private static void setNullableLong(PreparedStatement statement, int index, Long value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.BIGINT);
        } else {
            statement.setLong(index, value);
        }
    }
}
