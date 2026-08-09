package com.jobradar.outbox;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

public class OutboxRelayService {

    private final OutboxRepository repository;
    private final EventPublisher publisher;
    private final Clock clock;
    private final int batchSize;
    private final Duration claimLease;
    private final Duration initialBackoff;
    private final Duration maximumBackoff;

    public OutboxRelayService(
            OutboxRepository repository,
            EventPublisher publisher,
            Clock clock,
            int batchSize,
            Duration claimLease,
            Duration initialBackoff,
            Duration maximumBackoff) {
        if (batchSize < 1) {
            throw new IllegalArgumentException("Relay batch size must be positive");
        }
        this.repository = repository;
        this.publisher = publisher;
        this.clock = clock;
        this.batchSize = batchSize;
        this.claimLease = positive(claimLease, "claimLease");
        this.initialBackoff = positive(initialBackoff, "initialBackoff");
        this.maximumBackoff = positive(maximumBackoff, "maximumBackoff");
    }

    public RelayBatchResult relayAvailable(String owner) {
        Instant claimTime = clock.instant();
        List<OutboxMessage> claimed =
                repository.claimAvailable(claimTime, batchSize, owner, claimLease);
        int published = 0;
        int retries = 0;
        for (OutboxMessage message : claimed) {
            try {
                publisher.publish(message.event());
                repository.markPublished(message.id(), owner, clock.instant());
                published++;
            } catch (RuntimeException failure) {
                repository.scheduleRetry(
                        message.id(),
                        owner,
                        clock.instant(),
                        backoffFor(message.attemptCount()),
                        conciseError(failure));
                retries++;
            }
        }
        return new RelayBatchResult(claimed.size(), published, retries);
    }

    private Duration backoffFor(int attemptCount) {
        int exponent = Math.max(0, Math.min(attemptCount - 1, 20));
        long multiplier = 1L << exponent;
        try {
            Duration calculated = initialBackoff.multipliedBy(multiplier);
            return calculated.compareTo(maximumBackoff) > 0 ? maximumBackoff : calculated;
        } catch (ArithmeticException overflow) {
            return maximumBackoff;
        }
    }

    private static String conciseError(RuntimeException failure) {
        String message = failure.getMessage();
        String value = failure.getClass().getSimpleName()
                + (message == null || message.isBlank() ? "" : ": " + message);
        return value.length() <= 1000 ? value : value.substring(0, 1000);
    }

    private static Duration positive(Duration value, String field) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(field + " must be positive");
        }
        return value;
    }
}
