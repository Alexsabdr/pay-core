package com.paycore.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class OutboxEventTest {

    @Test
    void backsOffExponentiallyUpToTenMinutes() {
        Instant now = Instant.parse("2026-12-01T10:00:00Z");
        OutboxEvent event = new OutboxEvent("t-1", "transfer.completed", "{}", now);

        event.failed("503", now);
        assertThat(Duration.between(now, event.getNextAttemptAt())).hasSeconds(2);
        event.failed("503", now);
        assertThat(Duration.between(now, event.getNextAttemptAt())).hasSeconds(4);
        for (int i = 0; i < 20; i++) event.failed("503", now);
        assertThat(Duration.between(now, event.getNextAttemptAt())).hasMinutes(10);
        assertThat(event.getAttempts()).isEqualTo(22);
    }

    @Test
    void publishingClearsTheError() {
        Instant now = Instant.parse("2026-12-01T10:00:00Z");
        OutboxEvent event = new OutboxEvent("t-1", "transfer.completed", "{}", now);
        event.failed("timeout", now);
        event.published(now);
        assertThat(event.getPublishedAt()).isEqualTo(now);
        assertThat(event.getLastError()).isNull();
    }
}
