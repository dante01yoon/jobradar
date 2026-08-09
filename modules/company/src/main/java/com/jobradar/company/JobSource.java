package com.jobradar.company;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;

public record JobSource(
        Long id,
        long companyId,
        SourceType sourceType,
        String externalCompanyKey,
        Map<String, Object> configuration,
        boolean enabled,
        Duration crawlInterval,
        Instant nextCrawlAt,
        String leaseOwner,
        Instant leaseUntil,
        long lastScheduledGeneration,
        long lastAppliedGeneration,
        int consecutiveFailures,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public JobSource {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("Job source id must be positive");
        }
        if (companyId <= 0) {
            throw new IllegalArgumentException("Company id must be positive");
        }
        Objects.requireNonNull(sourceType, "sourceType");
        if (externalCompanyKey == null || externalCompanyKey.isBlank()) {
            throw new IllegalArgumentException("External company key must not be blank");
        }
        configuration = Map.copyOf(Objects.requireNonNull(configuration, "configuration"));
        if (crawlInterval == null || crawlInterval.isZero() || crawlInterval.isNegative()) {
            throw new IllegalArgumentException("Crawl interval must be positive");
        }
        Objects.requireNonNull(nextCrawlAt, "nextCrawlAt");
        if ((leaseOwner == null) != (leaseUntil == null)) {
            throw new IllegalArgumentException("Lease owner and expiry must be set together");
        }
        if (lastScheduledGeneration < 0 || lastAppliedGeneration < 0) {
            throw new IllegalArgumentException("Generations must not be negative");
        }
        if (lastAppliedGeneration > lastScheduledGeneration) {
            throw new IllegalArgumentException("Applied generation cannot exceed scheduled generation");
        }
        if (consecutiveFailures < 0) {
            throw new IllegalArgumentException("Consecutive failures must not be negative");
        }
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (version < 0) {
            throw new IllegalArgumentException("Job source version must not be negative");
        }
    }

    public static JobSource create(
            long companyId,
            SourceType sourceType,
            String externalCompanyKey,
            Map<String, Object> configuration,
            Duration crawlInterval,
            Instant now) {
        Objects.requireNonNull(now, "now");
        return new JobSource(
                null,
                companyId,
                sourceType,
                externalCompanyKey.trim(),
                configuration,
                true,
                crawlInterval,
                now,
                null,
                null,
                0,
                0,
                0,
                now,
                now,
                0);
    }

    public boolean isDueAt(Instant now) {
        Objects.requireNonNull(now, "now");
        return enabled && !nextCrawlAt.isAfter(now) && (leaseUntil == null || leaseUntil.isBefore(now));
    }

    public JobSource schedule(String owner, Instant now, Duration leaseDuration) {
        return schedule(owner, now, leaseDuration, crawlInterval);
    }

    public JobSource schedule(
            String owner, Instant now, Duration leaseDuration, Duration nextInterval) {
        if (!enabled) {
            throw new IllegalStateException("Disabled job source cannot be scheduled");
        }
        if (owner == null || owner.isBlank()) {
            throw new IllegalArgumentException("Lease owner must not be blank");
        }
        Objects.requireNonNull(now, "now");
        if (leaseDuration == null || leaseDuration.isZero() || leaseDuration.isNegative()) {
            throw new IllegalArgumentException("Lease duration must be positive");
        }
        if (nextInterval == null || nextInterval.isZero() || nextInterval.isNegative()) {
            throw new IllegalArgumentException("Next crawl interval must be positive");
        }
        return new JobSource(
                id,
                companyId,
                sourceType,
                externalCompanyKey,
                configuration,
                true,
                nextInterval,
                now.plus(nextInterval),
                owner,
                now.plus(leaseDuration),
                lastScheduledGeneration + 1,
                lastAppliedGeneration,
                consecutiveFailures,
                createdAt,
                now,
                version);
    }

    public JobSource applyGeneration(long generation, Instant now) {
        if (generation <= lastAppliedGeneration) {
            return this;
        }
        if (generation > lastScheduledGeneration) {
            throw new IllegalArgumentException("Cannot apply an unscheduled generation");
        }
        return new JobSource(
                id,
                companyId,
                sourceType,
                externalCompanyKey,
                configuration,
                enabled,
                crawlInterval,
                nextCrawlAt,
                leaseOwner,
                leaseUntil,
                lastScheduledGeneration,
                generation,
                0,
                createdAt,
                Objects.requireNonNull(now, "now"),
                version);
    }
}
