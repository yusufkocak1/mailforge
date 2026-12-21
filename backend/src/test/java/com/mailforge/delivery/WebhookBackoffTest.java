package com.mailforge.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class WebhookBackoffTest {

    @Test
    void backoffGrowsAndIsCapped() {
        assertThat(WebhookDispatcher.backoff(1)).isEqualTo(Duration.ofSeconds(30));
        assertThat(WebhookDispatcher.backoff(2)).isEqualTo(Duration.ofSeconds(60));
        assertThat(WebhookDispatcher.backoff(7)).isEqualTo(Duration.ofSeconds(1920));
        assertThat(WebhookDispatcher.backoff(30)).isEqualTo(Duration.ofHours(6));
    }
}
