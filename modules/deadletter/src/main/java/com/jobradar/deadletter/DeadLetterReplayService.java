package com.jobradar.deadletter;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;

@Service
public class DeadLetterReplayService {

    private final DeadLetterRepository deadLetters;
    private final DeadLetterReplayPublisher publisher;
    private final Clock clock;

    public DeadLetterReplayService(
            DeadLetterRepository deadLetters,
            DeadLetterReplayPublisher publisher,
            Clock clock) {
        this.deadLetters = deadLetters;
        this.publisher = publisher;
        this.clock = clock;
    }

    public List<DeadLetterEvent> findAll(int limit) {
        if (limit < 1 || limit > 500) {
            throw new IllegalArgumentException("Dead-letter limit must be between 1 and 500");
        }
        return deadLetters.findAll(limit);
    }

    public DeadLetterEvent replay(long id) {
        DeadLetterEvent claimed = deadLetters
                .claimForReplay(id, clock.instant(), Duration.ofMinutes(2))
                .orElseThrow(() -> new NoSuchElementException(
                        "Dead letter is missing or already being replayed: " + id));
        try {
            publisher.publish(
                    claimed.originalTopic(), claimed.messageKey(), claimed.payload());
            deadLetters.markReplayed(claimed.id(), clock.instant());
            return new DeadLetterEvent(
                    claimed.id(),
                    claimed.originalTopic(),
                    claimed.originalPartition(),
                    claimed.originalOffset(),
                    claimed.consumerGroup(),
                    claimed.eventId(),
                    claimed.messageKey(),
                    claimed.payload(),
                    claimed.exceptionClass(),
                    claimed.failureMessage(),
                    claimed.retryCount(),
                    DeadLetterStatus.REPLAYED,
                    null,
                    claimed.createdAt(),
                    clock.instant(),
                    claimed.version() + 1);
        } catch (RuntimeException exception) {
            deadLetters.releaseReplay(claimed.id());
            throw exception;
        }
    }
}
