package com.jobradar.company;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JobSourceTest {

    private static final Instant NOW = Instant.parse("2026-08-09T12:00:00Z");

    @Test
    void createsEnabledSourceDueImmediately() {
        JobSource source = JobSource.create(
                7L,
                SourceType.FIXTURE,
                "openai-careers",
                Map.of("fixture", "openai.json"),
                Duration.ofHours(1),
                NOW);

        assertThat(source.enabled()).isTrue();
        assertThat(source.nextCrawlAt()).isEqualTo(NOW);
        assertThat(source.lastScheduledGeneration()).isZero();
        assertThat(source.lastAppliedGeneration()).isZero();
    }

    @Test
    void rejectsNonPositiveCrawlInterval() {
        assertThatIllegalArgumentException().isThrownBy(() -> JobSource.create(
                7L,
                SourceType.FIXTURE,
                "openai-careers",
                Map.of(),
                Duration.ZERO,
                NOW));
    }
}
