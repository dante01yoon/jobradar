package com.jobradar.outbox;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record EventEnvelope(
        UUID eventId,
        String eventType,
        int eventVersion,
        Instant occurredAt,
        UUID correlationId,
        String aggregateType,
        long aggregateId,
        long aggregateVersion,
        Map<String, Object> payload) {

    public EventEnvelope {
        Objects.requireNonNull(eventId, "eventId");
        requireText(eventType, "eventType");
        if (eventVersion < 1) {
            throw new IllegalArgumentException("Event version must be positive");
        }
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(correlationId, "correlationId");
        requireText(aggregateType, "aggregateType");
        if (aggregateId < 1) {
            throw new IllegalArgumentException("Aggregate id must be positive");
        }
        if (aggregateVersion < 1) {
            throw new IllegalArgumentException("Aggregate version must be positive");
        }
        payload = Map.copyOf(Objects.requireNonNull(payload, "payload"));
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
