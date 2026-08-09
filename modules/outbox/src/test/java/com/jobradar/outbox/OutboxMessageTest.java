package com.jobradar.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OutboxMessageTest {

    private static final Instant NOW = Instant.parse("2026-08-09T12:00:00Z");

    @Test
    void followsClaimAndPublishTransition() {
        OutboxMessage pending = OutboxMessage.pending(1L, envelope(), NOW);

        OutboxMessage claimed = pending.claim("relay-1", NOW, Duration.ofSeconds(30));
        OutboxMessage published = claimed.markPublished("relay-1", NOW.plusSeconds(2));

        assertThat(claimed.status()).isEqualTo(OutboxStatus.CLAIMED);
        assertThat(claimed.claimUntil()).isEqualTo(NOW.plusSeconds(30));
        assertThat(published.status()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(published.publishedAt()).isEqualTo(NOW.plusSeconds(2));
    }

    @Test
    void onlyOwnerCanPublishClaimedMessage() {
        OutboxMessage claimed = OutboxMessage.pending(1L, envelope(), NOW)
                .claim("relay-1", NOW, Duration.ofSeconds(30));

        assertThatIllegalStateException()
                .isThrownBy(() -> claimed.markPublished("relay-2", NOW.plusSeconds(1)));
    }

    @Test
    void expiredClaimCanBeReclaimed() {
        OutboxMessage expired = OutboxMessage.pending(1L, envelope(), NOW)
                .claim("relay-1", NOW, Duration.ofSeconds(5));

        OutboxMessage reclaimed = expired.claim("relay-2", NOW.plusSeconds(6), Duration.ofSeconds(5));

        assertThat(reclaimed.claimedBy()).isEqualTo("relay-2");
        assertThat(reclaimed.attemptCount()).isEqualTo(2);
    }

    private static EventEnvelope envelope() {
        return new EventEnvelope(
                UUID.randomUUID(),
                "crawl.requested.v1",
                1,
                NOW,
                UUID.randomUUID(),
                "CrawlRun",
                42L,
                1L,
                Map.of("crawlRunId", 42L));
    }
}
