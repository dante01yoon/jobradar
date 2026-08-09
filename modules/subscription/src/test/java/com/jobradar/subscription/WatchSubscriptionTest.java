package com.jobradar.subscription;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WatchSubscriptionTest {

    @Test
    void matchesAllConfiguredDimensions() {
        WatchSubscription subscription = WatchSubscription.create(
                        1L,
                        2L,
                        "Seoul",
                        2,
                        5,
                        Set.of("Backend", "Platform"),
                        Set.of("Java", "Kafka"),
                        Instant.parse("2026-08-09T12:00:00Z"))
                .withId(3L);

        assertThat(subscription.matches(new PostingCandidate(
                        2L,
                        "Senior Backend Engineer",
                        "Build event systems with Kafka",
                        "Seoul, Korea",
                        3,
                        7)))
                .isTrue();
        assertThat(subscription.matches(new PostingCandidate(
                        2L,
                        "Frontend Engineer",
                        "React",
                        "Seoul, Korea",
                        3,
                        4)))
                .isFalse();
        assertThat(subscription.matches(new PostingCandidate(
                        2L,
                        "Backend Engineer",
                        "Java",
                        "Busan, Korea",
                        3,
                        4)))
                .isFalse();
    }
}
