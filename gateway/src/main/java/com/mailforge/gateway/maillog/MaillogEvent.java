package com.mailforge.gateway.maillog;

public sealed interface MaillogEvent {

    String queueId();

    record MessageIdAssigned(String queueId, String messageId) implements MaillogEvent {}

    record Delivery(String queueId, String recipient, String status, String dsn, String relay, String detail)
            implements MaillogEvent {}
}
