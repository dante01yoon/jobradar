package com.jobradar.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobradar.outbox.EventEnvelope;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class KafkaOutboxEventPublisherTest {

    @Test
    void usesJobSourceAsTheCrawlPartitionKeyAndAggregateForOtherEvents() {
        EventEnvelope crawl = event("crawl.completed.v1", 55L, Map.of("jobSourceId", 7L));
        EventEnvelope posting = event("posting.created.v1", 55L, Map.of("postingId", 55L));

        assertThat(KafkaOutboxEventPublisher.partitionKey(crawl)).isEqualTo("7");
        assertThat(KafkaOutboxEventPublisher.partitionKey(posting)).isEqualTo("55");
    }

    private static EventEnvelope event(
            String type, long aggregateId, Map<String, Object> payload) {
        return new EventEnvelope(
                UUID.randomUUID(),
                type,
                1,
                Instant.parse("2026-08-09T12:00:00Z"),
                UUID.randomUUID(),
                "Aggregate",
                aggregateId,
                1,
                payload);
    }
}
