package com.paycore.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.paycore.IntegrationTest;
import com.paycore.account.Account;
import com.paycore.user.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

class OutboxRelayIntegrationTest extends IntegrationTest {

    @Autowired OutboxRepository events;
    @Autowired TransactionTemplate tx;

    private final OutboxProperties properties = new OutboxProperties(Duration.ofSeconds(1), 500, 3, "", "s");

    @Test
    void everyMoneyMovementLeavesAnEvent() {
        long before = events.count();
        Account account = accountWith(user(Role.CLIENT), 50_000);
        assertThat(events.count()).isEqualTo(before + 1);
        OutboxEvent last = events.findAll().getLast();
        assertThat(last.getType()).isEqualTo("transfer.completed");
        assertThat(last.getPayload()).contains("\"amountMinor\":50000").contains("\"toAccountId\":" + account.getId());
    }

    @Test
    void failedDeliveryIsRetriedLaterAndThenGivenUp() {
        accountWith(user(Role.CLIENT), 1_000);
        drain();
        accountWith(user(Role.CLIENT), 2_000);
        Instant now = Instant.parse("2030-01-01T00:00:00Z");
        OutboxRelay broken = relay(e -> { throw new IllegalStateException("503 from partner"); }, now);

        assertThat(broken.relayOnce()).isZero();
        assertThat(broken.relayOnce()).as("not due yet: backoff").isZero();
        assertThat(events.countByPublishedAtIsNull()).isEqualTo(1);

        relay(e -> { throw new IllegalStateException("503"); }, now.plusSeconds(3)).relayOnce();
        relay(e -> { throw new IllegalStateException("503"); }, now.plusSeconds(60)).relayOnce();
        assertThat(events.countDead(3)).isEqualTo(1);

        List<OutboxEvent> delivered = new ArrayList<>();
        assertThat(relay(delivered::add, now.plusSeconds(3600)).relayOnce()).as("dead events stay for a human").isZero();
    }

    @Test
    void deliveredEventsAreMarked() {
        accountWith(user(Role.CLIENT), 1_000);
        List<OutboxEvent> delivered = new ArrayList<>();
        int count = relay(delivered::add, Instant.now().plusSeconds(1)).relayOnce();
        assertThat(count).isEqualTo(delivered.size()).isPositive();
        assertThat(events.findById(delivered.getFirst().getId()).orElseThrow().getPublishedAt()).isNotNull();
    }

    private void drain() {
        relay(e -> {}, Instant.now().plusSeconds(1)).relayOnce();
        while (events.due(Instant.now().plusSeconds(1), 3, org.springframework.data.domain.Pageable.ofSize(500)).size() > 0) {
            relay(e -> {}, Instant.now().plusSeconds(1)).relayOnce();
        }
    }

    private OutboxRelay relay(EventSink sink, Instant now) {
        return new OutboxRelay(events, sink, properties, tx, Clock.fixed(now, ZoneOffset.UTC));
    }
}
