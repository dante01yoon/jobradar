package com.jobradar.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class CrawlPriorityPolicyTest {

    @Test
    void combinesRecentPostingFrequencyAndLogScaledInterest() {
        CrawlScheduleDecision high = CrawlPriorityPolicy.decide(
                new CrawlPrioritySignals(100, 1_000, 100, 1_000), 10, 1);
        CrawlScheduleDecision medium = CrawlPriorityPolicy.decide(
                new CrawlPrioritySignals(0, 1_000, 100, 1_000), 10, 2);
        CrawlScheduleDecision low = CrawlPriorityPolicy.decide(
                CrawlPrioritySignals.empty(), 10, 3);

        assertThat(high.score()).isEqualTo(1.0);
        assertThat(high.priority()).isEqualTo(CrawlPriority.HIGH);
        assertWithinJitter(high.scheduledInterval(), Duration.ofMinutes(30));
        assertThat(medium.score()).isEqualTo(0.4);
        assertThat(medium.priority()).isEqualTo(CrawlPriority.MEDIUM);
        assertWithinJitter(medium.scheduledInterval(), Duration.ofHours(1));
        assertThat(low.score()).isZero();
        assertThat(low.priority()).isEqualTo(CrawlPriority.LOW);
        assertWithinJitter(low.scheduledInterval(), Duration.ofHours(6));
    }

    @Test
    void jitterIsStableForTheSameSourceGenerationAndChangesAcrossGenerations() {
        CrawlPrioritySignals signals = new CrawlPrioritySignals(1, 1, 1, 1);

        Duration first = CrawlPriorityPolicy.decide(signals, 7, 11).scheduledInterval();
        Duration repeated = CrawlPriorityPolicy.decide(signals, 7, 11).scheduledInterval();
        Duration next = CrawlPriorityPolicy.decide(signals, 7, 12).scheduledInterval();

        assertThat(repeated).isEqualTo(first);
        assertThat(next).isNotEqualTo(first);
    }

    @Test
    void logarithmicInterestPreventsLargestCompanyFromDominatingLinearly() {
        CrawlScheduleDecision decision = CrawlPriorityPolicy.decide(
                new CrawlPrioritySignals(0, 10, 0, 1_000), 3, 1);

        assertThat(decision.score()).isBetween(0.13, 0.15);
        assertThat(decision.priority()).isEqualTo(CrawlPriority.LOW);
    }

    private static void assertWithinJitter(Duration actual, Duration base) {
        assertThat(actual).isBetween(
                Duration.ofMillis(Math.round(base.toMillis() * 0.9)),
                Duration.ofMillis(Math.round(base.toMillis() * 1.1)));
    }
}
