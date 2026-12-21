package com.mailforge.gateway.maillog;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MaillogParser {

    private static final Pattern LINE = Pattern.compile(
            "postfix(?:/[\\w-]+)*\\[\\d+\\]: ([0-9A-Za-z]{5,}): (.*)$");
    private static final Pattern MESSAGE_ID = Pattern.compile("^message-id=<?([^>\\s]*)>?$");
    private static final Pattern DELIVERY = Pattern.compile(
            "^to=<([^>]*)>,(?:.*? relay=([^,]+),)?.*? dsn=([0-9.]+), status=(sent|deferred|bounced) \\((.*)\\)$");
    private static final Pattern EXPIRED = Pattern.compile("^from=<[^>]*>, status=expired, (.*)$");

    public static Optional<MaillogEvent> parse(String line) {
        Matcher matcher = LINE.matcher(line);
        if (!matcher.find()) {
            return Optional.empty();
        }
        String queueId = matcher.group(1);
        String rest = matcher.group(2);

        Matcher messageId = MESSAGE_ID.matcher(rest);
        if (messageId.matches()) {
            return messageId.group(1).isEmpty()
                    ? Optional.empty()
                    : Optional.of(new MaillogEvent.MessageIdAssigned(queueId, messageId.group(1)));
        }
        Matcher delivery = DELIVERY.matcher(rest);
        if (delivery.matches()) {
            return Optional.of(new MaillogEvent.Delivery(
                    queueId,
                    delivery.group(1).toLowerCase(Locale.ROOT),
                    delivery.group(4).toUpperCase(Locale.ROOT),
                    delivery.group(3),
                    delivery.group(2),
                    delivery.group(5)));
        }
        Matcher expired = EXPIRED.matcher(rest);
        if (expired.matches()) {
            return Optional.of(new MaillogEvent.Delivery(queueId, "*", "EXPIRED", null, null, expired.group(1)));
        }
        return Optional.empty();
    }

    private MaillogParser() {}
}
