package com.jobradar.outbox;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public record OutboxMessage(
        long id,
        EventEnvelope event,
        OutboxStatus status,
        Instant availableAt,
        String claimedBy,
        Instant claimUntil,
        int attemptCount,
        Instant publishedAt,
        String lastError,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public OutboxMessage {
        if (id < 1) {
            throw new IllegalArgumentException("Outbox id must be positive");
        }
        Objects.requireNonNull(event, "event");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(availableAt, "availableAt");
        if ((claimedBy == null) != (claimUntil == null)) {
            throw new IllegalArgumentException("Claim owner and expiry must be set together");
        }
        if (attemptCount < 0) {
            throw new IllegalArgumentException("Attempt count must not be negative");
        }
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (version < 0) {
            throw new IllegalArgumentException("Outbox version must not be negative");
        }
    }

    public static OutboxMessage pending(long id, EventEnvelope event, Instant now) {
        Objects.requireNonNull(now, "now");
        return new OutboxMessage(
                id, event, OutboxStatus.PENDING, now, null, null, 0, null, null, now, now, 0);
    }

    public OutboxMessage claim(String owner, Instant now, Duration leaseDuration) {
        requireText(owner, "owner");
        Objects.requireNonNull(now, "now");
        if (leaseDuration == null || leaseDuration.isZero() || leaseDuration.isNegative()) {
            throw new IllegalArgumentException("Lease duration must be positive");
        }
        boolean claimable = switch (status) {
            case PENDING, RETRY_WAIT -> !availableAt.isAfter(now);
            case CLAIMED -> !claimUntil.isAfter(now);
            case PUBLISHED -> false;
        };
        if (!claimable) {
            throw new IllegalStateException("Outbox message is not claimable from " + status);
        }
        return new OutboxMessage(
                id,
                event,
                OutboxStatus.CLAIMED,
                availableAt,
                owner,
                now.plus(leaseDuration),
                attemptCount + 1,
                null,
                lastError,
                createdAt,
                now,
                version);
    }

    public OutboxMessage markPublished(String owner, Instant now) {
        requireText(owner, "owner");
        Objects.requireNonNull(now, "now");
        if (status != OutboxStatus.CLAIMED || !owner.equals(claimedBy)) {
            throw new IllegalStateException("Only the current claim owner can publish the message");
        }
        return new OutboxMessage(
                id,
                event,
                OutboxStatus.PUBLISHED,
                availableAt,
                claimedBy,
                claimUntil,
                attemptCount,
                now,
                null,
                createdAt,
                now,
                version);
    }

    public OutboxMessage scheduleRetry(String owner, Instant now, Duration backoff, String error) {
        requireText(owner, "owner");
        Objects.requireNonNull(now, "now");
        if (status != OutboxStatus.CLAIMED || !owner.equals(claimedBy)) {
            throw new IllegalStateException("Only the current claim owner can retry the message");
        }
        if (backoff == null || backoff.isNegative()) {
            throw new IllegalArgumentException("Backoff must not be negative");
        }
        requireText(error, "error");
        return new OutboxMessage(
                id,
                event,
                OutboxStatus.RETRY_WAIT,
                now.plus(backoff),
                null,
                null,
                attemptCount,
                null,
                error,
                createdAt,
                now,
                version);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
