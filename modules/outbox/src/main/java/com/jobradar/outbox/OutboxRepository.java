package com.jobradar.outbox;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OutboxRepository {

    OutboxMessage append(EventEnvelope event, Instant availableAt);

    Optional<OutboxMessage> findByEventId(java.util.UUID eventId);

    List<OutboxMessage> claimAvailable(Instant now, int limit, String claimant, Duration leaseDuration);

    void markPublished(long outboxId, String claimant, Instant publishedAt);

    void scheduleRetry(long outboxId, String claimant, Instant now, Duration backoff, String error);

    long countPending();
}
