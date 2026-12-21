package com.mailforge.gateway.policy;

import java.sql.SQLException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Decides Postfix policy requests for authenticated submission (ports 587 and 465). */
public class PolicyEngine {

    static final String DUNNO = "DUNNO";
    private static final Logger log = LoggerFactory.getLogger(PolicyEngine.class);

    private final SenderAccountRepository accounts;
    private final SendCounterRepository counters;
    private final OutboundMessageRepository messages;
    private final Clock clock;

    public PolicyEngine(SenderAccountRepository accounts, SendCounterRepository counters,
                        OutboundMessageRepository messages, Clock clock) {
        this.accounts = accounts;
        this.counters = counters;
        this.messages = messages;
        this.clock = clock;
    }

    public String decide(Map<String, String> request) {
        String login = request.getOrDefault("sasl_username", "");
        if (login.isBlank()) {
            return DUNNO;
        }
        try {
            Optional<SenderAccount> found = accounts.findByLogin(login);
            if (found.isEmpty()) {
                return "REJECT 5.7.1 Unknown sender account";
            }
            SenderAccount account = found.get();
            return switch (request.getOrDefault("protocol_state", "")) {
                case "RCPT" -> checkRecipient(account, request);
                case "END-OF-MESSAGE" -> recordMessage(account, request);
                default -> DUNNO;
            };
        } catch (SQLException e) {
            log.error("policy lookup failed for {}", login, e);
            return "DEFER_IF_PERMIT 4.3.0 Temporary policy failure";
        }
    }

    private String checkRecipient(SenderAccount account, Map<String, String> request) throws SQLException {
        if (!account.tenantActive()) {
            return "REJECT 5.7.1 Sending is suspended for this organization";
        }
        if (!account.active()) {
            return "REJECT 5.7.1 Sending is suspended for this account";
        }
        if (!IpMatcher.matchesAny(request.getOrDefault("client_address", ""), account.allowedIps())) {
            return "REJECT 5.7.1 Client address is not allowed for this credential";
        }
        Optional<CounterCheck> exceeded = counters.consume(checksFor(account), clock.instant());
        if (exceeded.isPresent()) {
            CounterCheck check = exceeded.get();
            String scope = check.subjectType().equals("TENANT") ? "organization" : "account";
            return "DEFER_IF_PERMIT 4.7.1 Sending limit reached for this " + scope + " ("
                    + check.limit() + " per " + check.window().name().toLowerCase() + ")";
        }
        return DUNNO;
    }

    static List<CounterCheck> checksFor(SenderAccount account) {
        List<CounterCheck> checks = new ArrayList<>();
        String type = account.kind().name();
        checks.add(new CounterCheck(type, account.id(), CounterWindow.MINUTE, account.perMinuteLimit()));
        checks.add(new CounterCheck(type, account.id(), CounterWindow.HOUR, account.perHourLimit()));
        checks.add(new CounterCheck(type, account.id(), CounterWindow.DAY, account.perDayLimit()));
        checks.add(new CounterCheck("TENANT", account.tenantId(), CounterWindow.HOUR, 0));
        checks.add(new CounterCheck("TENANT", account.tenantId(), CounterWindow.DAY, account.tenantDailyLimit()));
        return checks;
    }

    private String recordMessage(SenderAccount account, Map<String, String> request) throws SQLException {
        String queueId = request.getOrDefault("queue_id", "");
        if (!queueId.isBlank()) {
            messages.save(new OutboundMessage(
                    queueId,
                    account,
                    request.get("sender"),
                    parseInt(request.get("recipient_count")),
                    parseLong(request.get("size")),
                    request.get("client_address")));
        }
        return DUNNO;
    }

    private static int parseInt(String value) {
        try {
            return value == null ? 0 : Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static long parseLong(String value) {
        try {
            return value == null ? 0 : Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
