package com.jobradar.deadletter;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface DeadLetterRepository {

    DeadLetterEvent recordIfAbsent(DeadLetterEvent event);

    List<DeadLetterEvent> findAll(int limit);

    Optional<DeadLetterEvent> claimForReplay(
            long id, Instant now, Duration leaseDuration);

    void markReplayed(long id, Instant replayedAt);

    void releaseReplay(long id);
}
