package com.jobradar.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OutboxRelayServiceTest {

    private static final Instant NOW = Instant.parse("2026-08-09T12:00:00Z");

    @Test
    void marksAcknowledgedEventsPublishedAndFailuresForRetry() {
        FakeRepository repository = new FakeRepository(List.of(message(1), message(2)));
        EventPublisher publisher = event -> {
            if (event.aggregateId() == 2L) {
                throw new IllegalStateException("broker unavailable");
            }
        };
        OutboxRelayService relay = new OutboxRelayService(
                repository,
                publisher,
                Clock.fixed(NOW, ZoneOffset.UTC),
                10,
                Duration.ofSeconds(30),
                Duration.ofSeconds(5),
                Duration.ofMinutes(5));

        RelayBatchResult result = relay.relayAvailable("relay-1");

        assertThat(result).isEqualTo(new RelayBatchResult(2, 1, 1));
        assertThat(repository.published).containsExactly(1L);
        assertThat(repository.retried).containsExactly(2L);
        assertThat(repository.retryBackoff).isEqualTo(Duration.ofSeconds(5));
    }

    private static OutboxMessage message(long id) {
        return OutboxMessage.pending(
                        id,
                        new EventEnvelope(
                                UUID.randomUUID(),
                                "crawl.requested.v1",
                                1,
                                NOW,
                                UUID.randomUUID(),
                                "CrawlRun",
                                id,
                                1,
                                Map.of("crawlRunId", id)),
                        NOW)
                .claim("relay-1", NOW, Duration.ofSeconds(30));
    }

    private static final class FakeRepository implements OutboxRepository {
        private final List<OutboxMessage> claimed;
        private final List<Long> published = new ArrayList<>();
        private final List<Long> retried = new ArrayList<>();
        private Duration retryBackoff;

        private FakeRepository(List<OutboxMessage> claimed) {
            this.claimed = claimed;
        }

        @Override
        public OutboxMessage append(EventEnvelope event, Instant availableAt) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<OutboxMessage> findByEventId(UUID eventId) {
            return Optional.empty();
        }

        @Override
        public List<OutboxMessage> claimAvailable(
                Instant now, int limit, String claimant, Duration leaseDuration) {
            return claimed;
        }

        @Override
        public void markPublished(long outboxId, String claimant, Instant publishedAt) {
            published.add(outboxId);
        }

        @Override
        public void scheduleRetry(
                long outboxId, String claimant, Instant now, Duration backoff, String error) {
            retried.add(outboxId);
            retryBackoff = backoff;
        }

        @Override
        public long countPending() {
            return 0;
        }
    }
}
