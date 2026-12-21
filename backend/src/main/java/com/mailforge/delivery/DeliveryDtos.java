package com.mailforge.delivery;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class DeliveryDtos {

    public record DeliveryRow(Long id, Long messageId, String queueId, String messageIdHeader, String login,
                              String sender, String recipient, String status, String dsn, String detail,
                              String relay, Instant occurredAt) {}

    public record DeliveryPage(List<DeliveryRow> items, int page, int size, long total) {}

    public record DayStats(LocalDate day, long sent, long bounced, long deferred) {}

    public record Overview(long sentToday, long bouncedToday, long deferredToday, long submittedToday,
                           int dailySendLimit, long domains, long unverifiedDomains, long mailboxes,
                           long activeCredentials, long suspendedCredentials, boolean smtpEnabled,
                           boolean inboxEnabled, List<DayStats> lastSevenDays, List<String> warnings) {}

    private DeliveryDtos() {}
}
