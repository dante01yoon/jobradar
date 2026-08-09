package com.jobradar.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CrawlRunTest {

    private static final Instant NOW = Instant.parse("2026-08-09T12:00:00Z");

    @Test
    void followsCollectionAndProcessingHappyPath() {
        CrawlRun requested = CrawlRun.requested(11L, 3L, UUID.randomUUID(), NOW);

        CrawlRun collecting = requested.startCollection(NOW.plusSeconds(1));
        CrawlRun collected = collecting.completeCollection(
                CrawlResult.FULL_SUCCESS, 25, "fixture:1.0.0", NOW.plusSeconds(2));
        CrawlRun processing = collected.startProcessing("processor-1", NOW.plusSeconds(3), NOW.plusSeconds(33));
        CrawlRun processed = processing.completeProcessing(NOW.plusSeconds(4));

        assertThat(processed.status()).isEqualTo(CrawlRunStatus.PROCESSED);
        assertThat(processed.itemCount()).isEqualTo(25);
        assertThat(processed.adapterVersion()).isEqualTo("fixture:1.0.0");
    }

    @Test
    void cannotProcessFailedCollection() {
        CrawlRun failed = CrawlRun.requested(11L, 3L, UUID.randomUUID(), NOW)
                .startCollection(NOW.plusSeconds(1))
                .failCollection("FIXTURE_INVALID", "Fixture is invalid", NOW.plusSeconds(2));

        assertThatIllegalStateException().isThrownBy(() -> failed.startProcessing(
                "processor-1", NOW.plusSeconds(3), NOW.plusSeconds(33)));
    }

    @Test
    void canTerminateAsStaleWithoutChangingPostingState() {
        CrawlRun collected = CrawlRun.requested(11L, 3L, UUID.randomUUID(), NOW)
                .startCollection(NOW.plusSeconds(1))
                .completeCollection(CrawlResult.FULL_SUCCESS, 2, "fixture:1.0.0", NOW.plusSeconds(2));

        assertThat(collected.markStale(NOW.plusSeconds(3)).status()).isEqualTo(CrawlRunStatus.STALE);
    }
}
