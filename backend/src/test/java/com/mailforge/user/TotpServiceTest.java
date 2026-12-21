package com.mailforge.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class TotpServiceTest {

    /** RFC 6238 appendix B, SHA-1 seed "12345678901234567890" in base32. */
    private static final String RFC_SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    @Test
    void matchesRfcTestVectors() {
        TotpService service = new TotpService();
        assertThat(service.code(RFC_SECRET, 59 / 30)).isEqualTo("287082");
        assertThat(service.code(RFC_SECRET, 1111111109L / 30)).isEqualTo("081804");
        assertThat(service.code(RFC_SECRET, 2000000000L / 30)).isEqualTo("279037");
    }

    @Test
    void acceptsAdjacentStepsOnly() {
        Clock clock = Clock.fixed(Instant.ofEpochSecond(1111111109L), ZoneOffset.UTC);
        TotpService service = new TotpService(clock);
        assertThat(service.verify(RFC_SECRET, "081804")).isTrue();
        assertThat(service.verify(RFC_SECRET, service.code(RFC_SECRET, 1111111109L / 30 + 1))).isTrue();
        assertThat(service.verify(RFC_SECRET, service.code(RFC_SECRET, 1111111109L / 30 + 3))).isFalse();
        assertThat(service.verify(RFC_SECRET, "abc")).isFalse();
    }

    @Test
    void generatedSecretsRoundTrip() {
        TotpService service = new TotpService();
        String secret = service.newSecret();
        assertThat(secret).matches("[A-Z2-7]{32}");
        assertThat(service.otpAuthUri(secret, "a@b.test")).startsWith("otpauth://totp/MailForge%3Aa%40b.test?secret=");
    }
}
