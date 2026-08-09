package com.jobradar.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EventEnvelopeTest {

    @Test
    void createsImmutableEnvelope() {
        UUID eventId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("crawlRunId", 42L);

        EventEnvelope envelope = new EventEnvelope(
                eventId,
                "crawl.requested.v1",
                1,
                Instant.parse("2026-08-09T12:00:00Z"),
                correlationId,
                "CrawlRun",
                42L,
                1L,
                payload);
        payload.put("crawlRunId", 99L);

        assertThat(envelope.eventId()).isEqualTo(eventId);
        assertThat(envelope.payload()).containsEntry("crawlRunId", 42L);
    }

    @Test
    void rejectsNonPositiveVersions() {
        assertThatIllegalArgumentException().isThrownBy(() -> new EventEnvelope(
                UUID.randomUUID(),
                "crawl.requested.v1",
                0,
                Instant.now(),
                UUID.randomUUID(),
                "CrawlRun",
                42L,
                1L,
                Map.of()));
    }
}
