package com.mailforge.gateway.maillog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MaillogParserTest {

    @Test
    void parsesSentDelivery() {
        var event = (MaillogEvent.Delivery) MaillogParser.parse(
                "Dec 21 12:00:01 mail postfix/smtp[812]: 4ABCD12EF3: to=<User@Example.com>, "
                        + "relay=mx.example.com[192.0.2.10]:25, delay=1.2, delays=0.1/0/0.4/0.7, "
                        + "dsn=2.0.0, status=sent (250 2.0.0 Ok: queued as 99)").orElseThrow();
        assertEquals("4ABCD12EF3", event.queueId());
        assertEquals("user@example.com", event.recipient());
        assertEquals("SENT", event.status());
        assertEquals("2.0.0", event.dsn());
        assertEquals("mx.example.com[192.0.2.10]:25", event.relay());
        assertEquals("250 2.0.0 Ok: queued as 99", event.detail());
    }

    @Test
    void parsesBounceWithOrigTo() {
        var event = (MaillogEvent.Delivery) MaillogParser.parse(
                "2026-12-21T12:00:01.123+03:00 mail postfix/smtp[9]: 4Q1X2Y: to=<a@b.org>, orig_to=<x@b.org>, "
                        + "relay=mx.b.org[198.51.100.1]:25, delay=0.5, delays=0/0/0.2/0.3, dsn=5.1.1, "
                        + "status=bounced (host mx.b.org said: 550 5.1.1 User unknown (in reply to RCPT TO command))")
                .orElseThrow();
        assertEquals("BOUNCED", event.status());
        assertEquals("5.1.1", event.dsn());
        assertTrue(event.detail().contains("User unknown"));
    }

    @Test
    void parsesDeferredWithoutRelay() {
        var event = (MaillogEvent.Delivery) MaillogParser.parse(
                "Dec 21 12:00:01 mail postfix/smtp[9]: 4Q1X2Y: to=<a@b.org>, relay=none, delay=30, "
                        + "delays=0/0/30/0, dsn=4.4.1, status=deferred (connect to mx.b.org: Connection timed out)")
                .orElseThrow();
        assertEquals("DEFERRED", event.status());
        assertEquals("none", event.relay());
    }

    @Test
    void parsesLmtpDeliveryAndMessageId() {
        var delivery = (MaillogEvent.Delivery) MaillogParser.parse(
                "Dec 21 12:00:01 mail postfix/lmtp[77]: 4Q1X2Y: to=<box@local.test>, "
                        + "relay=mailforge-dovecot[172.18.0.9]:24, delay=0.1, delays=0/0/0/0.1, dsn=2.0.0, "
                        + "status=sent (250 2.0.0 <box@local.test> Saved)").orElseThrow();
        assertEquals("SENT", delivery.status());

        var messageId = (MaillogEvent.MessageIdAssigned) MaillogParser.parse(
                "Dec 21 12:00:00 mail postfix/cleanup[70]: 4Q1X2Y: message-id=<abc.123@app.example>")
                .orElseThrow();
        assertEquals("abc.123@app.example", messageId.messageId());
    }

    @Test
    void parsesExpiry() {
        var event = (MaillogEvent.Delivery) MaillogParser.parse(
                "Dec 21 12:00:00 mail postfix/qmgr[60]: 4Q1X2Y: from=<s@a.test>, status=expired, returned to sender")
                .orElseThrow();
        assertEquals("EXPIRED", event.status());
        assertEquals("*", event.recipient());
    }

    @Test
    void ignoresOtherLines() {
        assertTrue(MaillogParser.parse("Dec 21 12:00:00 mail postfix/qmgr[60]: 4Q1X2Y: removed").isEmpty());
        assertTrue(MaillogParser.parse("Dec 21 12:00:00 mail postfix/smtpd[1]: connect from x[1.2.3.4]").isEmpty());
    }
}
