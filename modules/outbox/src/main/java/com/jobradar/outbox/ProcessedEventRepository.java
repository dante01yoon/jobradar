package com.jobradar.outbox;

import java.time.Instant;
import java.util.UUID;

public interface ProcessedEventRepository {

    boolean recordIfAbsent(String consumerName, UUID eventId, Instant processedAt);
}
