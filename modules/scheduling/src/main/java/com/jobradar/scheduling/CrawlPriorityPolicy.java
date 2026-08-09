package com.jobradar.scheduling;

import java.time.Duration;

public final class CrawlPriorityPolicy {

    private static final Duration HIGH_INTERVAL = Duration.ofMinutes(30);
    private static final Duration MEDIUM_INTERVAL = Duration.ofHours(1);
    private static final Duration LOW_INTERVAL = Duration.ofHours(6);

    private CrawlPriorityPolicy() {}

    public static CrawlScheduleDecision decide(
            CrawlPrioritySignals signals, long sourceId, long nextGeneration) {
        if (sourceId <= 0 || nextGeneration <= 0) {
            throw new IllegalArgumentException("Source and generation must be positive");
        }
        double recentScore = normalize(signals.recentPostings(), signals.maximumRecentPostings());
        double interestScore = logarithmicNormalize(
                signals.interestedUsers(), signals.maximumInterestedUsers());
        double score = (0.6 * recentScore) + (0.4 * interestScore);
        CrawlPriority priority;
        Duration base;
        if (score >= 0.70) {
            priority = CrawlPriority.HIGH;
            base = HIGH_INTERVAL;
        } else if (score >= 0.30) {
            priority = CrawlPriority.MEDIUM;
            base = MEDIUM_INTERVAL;
        } else {
            priority = CrawlPriority.LOW;
            base = LOW_INTERVAL;
        }
        return new CrawlScheduleDecision(
                score,
                priority,
                base,
                applyDeterministicJitter(base, sourceId, nextGeneration));
    }

    private static double normalize(long value, long maximum) {
        return maximum == 0 ? 0 : Math.min(1.0, (double) value / maximum);
    }

    private static double logarithmicNormalize(long value, long maximum) {
        return maximum == 0 ? 0 : Math.log1p(value) / Math.log1p(maximum);
    }

    private static Duration applyDeterministicJitter(
            Duration base, long sourceId, long generation) {
        long mixed = mix(sourceId ^ Long.rotateLeft(generation, 23));
        double jitter = (Math.floorMod(mixed, 2_001) - 1_000) / 10_000.0;
        return Duration.ofMillis(Math.round(base.toMillis() * (1.0 + jitter)));
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
}
