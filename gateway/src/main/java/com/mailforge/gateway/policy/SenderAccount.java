package com.mailforge.gateway.policy;

import java.util.List;

public record SenderAccount(
        Kind kind,
        long id,
        long tenantId,
        String login,
        boolean active,
        boolean tenantActive,
        int perMinuteLimit,
        int perHourLimit,
        int perDayLimit,
        int tenantDailyLimit,
        List<String> allowedIps) {

    public enum Kind { CREDENTIAL, MAILBOX }
}
